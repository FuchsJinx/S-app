package com.example.s_app.sync

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class FirestoreRestGateway(
    private val httpClient: HttpClient = SyncHttpClient.instance,
) : FirestoreGateway {
    override fun isAvailable(): Boolean = FirebaseRemoteConfig.isConfigured

    override fun isRemoteEmpty(): Boolean = runBlocking {
        runCatching {
            fetchDocumentPayload(
                FirestoreSyncSupport.META_COLLECTION,
                FirestoreSyncSupport.META_STATUS_DOCUMENT_ID,
            ) == null
        }.getOrDefault(false)
    }

    override fun fetchRemoteSnapshotEpoch(): Long = runBlocking {
        runCatching {
            fetchDocumentPayload(
                FirestoreSyncSupport.META_COLLECTION,
                FirestoreSyncSupport.META_STATUS_DOCUMENT_ID,
            )?.get(FirestoreSyncSupport.FIELD_UPDATED_AT)?.toLongOrNull() ?: 0L
        }.getOrDefault(0L)
    }

    override fun pullTableSnapshots(): SyncPullResult = runBlocking {
        val records = mutableListOf<SyncRecord>()
        val errors = mutableListOf<String>()
        if (isRemoteEmpty()) {
            return@runBlocking SyncPullResult(records = emptyList(), errors = emptyList())
        }
        val metaPayload = runCatching {
            fetchDocumentPayload(
                FirestoreSyncSupport.META_COLLECTION,
                FirestoreSyncSupport.META_STATUS_DOCUMENT_ID,
            )
        }.getOrNull()
        val tables = metaPayload
            ?.get("tables_list")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        if (tables.isEmpty()) {
            errors += "В облаке нет списка таблиц для загрузки"
            return@runBlocking SyncPullResult(records = emptyList(), errors = errors)
        }
        coroutineScope {
            tables.map { tableName ->
                async {
                    runCatching { fetchTableSnapshots(tableName) }
                        .onFailure { error ->
                            synchronized(errors) {
                                errors += "Не удалось загрузить $tableName: ${error.message ?: "ошибка Firestore"}"
                            }
                        }
                        .getOrDefault(emptyList())
                }
            }.awaitAll().forEach { records += it }
        }
        SyncPullResult(records = records, errors = errors)
    }

    private suspend fun fetchTableSnapshots(tableName: String): List<SyncRecord> {
        val collectionId = FirestoreSyncSupport.collectionForTable(tableName)
        val firstChunk = fetchSnapshotDocument(collectionId, "${FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID}_0", tableName)
        if (firstChunk != null) {
            val chunkCount = firstChunk.payload["chunk_count"]?.toIntOrNull() ?: 1
            if (chunkCount <= 1) return listOf(firstChunk)
            return (0 until chunkCount).mapNotNull { index ->
                if (index == 0) firstChunk
                else fetchSnapshotDocument(collectionId, "${FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID}_$index", tableName)
            }
        }
        return listOfNotNull(
            fetchSnapshotDocument(collectionId, FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID, tableName),
        )
    }

    private suspend fun fetchSnapshotDocument(
        collectionId: String,
        documentId: String,
        tableName: String,
    ): SyncRecord? {
        val fields = fetchDocumentPayload(collectionId, documentId) ?: return null
        if (fields["rows_data"].isNullOrBlank()) return null
        val updatedAt = fields[FirestoreSyncSupport.FIELD_UPDATED_AT]?.toLongOrNull() ?: 0L
        val chunkIndex = documentId.removePrefix(FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID).removePrefix("_")
            .toIntOrNull()
        return SyncRecord(
            entityType = SyncEntityType.TableSnapshot,
            entityId = tableName.hashCode().toLong() and 0x7FFFFFFFFFFFFFFFL + (chunkIndex ?: 0),
            payload = buildMap {
                put(FirestoreSyncSupport.FIELD_TABLE_NAME, tableName)
                fields.forEach { (key, value) -> if (value != null) put(key, value) }
            },
            updatedAtEpochMs = updatedAt,
            isPendingLocal = false,
        )
    }

    override fun pushRecords(records: List<SyncRecord>): SyncPushResult = runBlocking {
        val accepted = mutableListOf<String>()
        val conflicts = mutableListOf<SyncConflict>()
        val errors = mutableListOf<String>()

        records.forEach { record ->
            runCatching {
                val collection = record.remoteCollection()
                val documentId = record.remoteDocumentId()
                val remotePayload = fetchDocumentPayload(collection, documentId)
                if (remotePayload != null && record.isPendingLocal && !record.forceOverwrite &&
                    record.entityType != SyncEntityType.TableSnapshot &&
                    FirestoreSyncSupport.hasPayloadConflict(remotePayload, record)
                ) {
                    conflicts += SyncConflict(
                        entityType = record.entityType,
                        entityId = record.entityId,
                        localSummary = FirestoreSyncSupport.summarizePayload(record.payload),
                        remoteSummary = FirestoreSyncSupport.summarizePayload(remotePayload),
                        resolution = SyncConflictResolution.PreferNewest,
                    )
                    val remoteUpdatedAt = remotePayload[FirestoreSyncSupport.FIELD_UPDATED_AT]?.toLongOrNull() ?: 0L
                    if (remoteUpdatedAt >= record.updatedAtEpochMs) {
                        return@forEach
                    }
                }
                upsertDocument(record, collection, documentId)
                accepted += record.acceptanceKey()
            }.onFailure { error ->
                errors += "Не удалось отправить ${record.acceptanceKey()}: ${error.message ?: "ошибка Firestore"}"
            }
        }

        SyncPushResult(acceptedIds = accepted, conflicts = conflicts, errors = errors)
    }

    override fun pullRecords(sinceEpochMs: Long): SyncPullResult = runBlocking {
        val records = mutableListOf<SyncRecord>()
        val errors = mutableListOf<String>()
        listOf("lesson_instances", "schedule_replacements").forEach { tableName ->
            runCatching {
                records += queryIncrementalTable(tableName, sinceEpochMs)
            }.onFailure { error ->
                errors += error.message ?: "Не удалось получить $tableName"
            }
        }
        SyncPullResult(records = records, errors = errors)
    }

    private suspend fun queryIncrementalTable(tableName: String, sinceEpochMs: Long): List<SyncRecord> {
        val collectionId = FirestoreSyncSupport.collectionForTable(tableName)
        val response = httpClient.post(FirebaseRemoteConfig.queryUrl()) {
            parameter("key", FirebaseRemoteConfig.API_KEY)
            contentType(ContentType.Application.Json)
            setBody(buildIncrementalQuery(collectionId, sinceEpochMs))
        }
        if (!response.status.isSuccess()) {
            error(parseFirestoreError(response.bodyAsText()))
        }
        val body = response.body<JsonArray>()
        return body.mapNotNull { element ->
            val document = element.jsonObject["document"]?.jsonObject ?: return@mapNotNull null
            parseIncrementalDocument(document, tableName)
        }
    }

    private suspend fun fetchDocumentPayload(collection: String, documentId: String): Map<String, String?>? {
        val url = documentUrl(collection, documentId)
        val response = httpClient.get(url) {
            parameter("key", FirebaseRemoteConfig.API_KEY)
        }
        if (response.status.value == 404) return null
        if (!response.status.isSuccess()) {
            error(parseFirestoreError(response.bodyAsText()))
        }
        val document = response.body<JsonObject>()
        return parseFields(document["fields"]?.jsonObject)
    }

    private suspend fun upsertDocument(record: SyncRecord, collection: String, documentId: String) {
        val fieldNames = buildFieldNames(record)
        val url = buildString {
            append(documentUrl(collection, documentId))
            append("?key=")
            append(FirebaseRemoteConfig.API_KEY)
            fieldNames.forEach { field ->
                append("&updateMask.fieldPaths=")
                append(field)
            }
        }
        val response = httpClient.patch(url) {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("fields", buildFieldsJson(record)) })
        }
        if (!response.status.isSuccess()) {
            error(parseFirestoreError(response.bodyAsText()))
        }
    }

    private fun documentUrl(collection: String, documentId: String): String =
        "${FirebaseRemoteConfig.documentsBaseUrl()}/$collection/$documentId"

    private fun buildFieldNames(record: SyncRecord): List<String> {
        val names = record.payload.filterValues { it != null }.keys.toMutableList()
        if (record.entityType != SyncEntityType.TableSnapshot) {
            names += FirestoreSyncSupport.FIELD_ENTITY_TYPE
            names += FirestoreSyncSupport.FIELD_ENTITY_ID
        }
        names += FirestoreSyncSupport.FIELD_UPDATED_AT
        return names.distinct()
    }

    private fun buildFieldsJson(record: SyncRecord): JsonObject = buildJsonObject {
        record.payload.filterValues { it != null }.forEach { (key, value) ->
            put(key, stringField(value!!))
        }
        if (record.entityType != SyncEntityType.TableSnapshot) {
            put(FirestoreSyncSupport.FIELD_ENTITY_TYPE, stringField(record.entityType.firestoreKey))
            put(FirestoreSyncSupport.FIELD_ENTITY_ID, stringField(record.entityId.toString()))
        }
        put(FirestoreSyncSupport.FIELD_UPDATED_AT, integerField(record.updatedAtEpochMs))
    }

    private fun buildIncrementalQuery(collectionId: String, sinceEpochMs: Long): JsonObject = buildJsonObject {
        putJsonObject("structuredQuery") {
            put(
                "from",
                buildJsonArray {
                    add(buildJsonObject { put("collectionId", JsonPrimitive(collectionId)) })
                },
            )
            putJsonObject("where") {
                putJsonObject("fieldFilter") {
                    putJsonObject("field") {
                        put("fieldPath", JsonPrimitive(FirestoreSyncSupport.FIELD_UPDATED_AT))
                    }
                    put("op", JsonPrimitive("GREATER_THAN"))
                    put("value", integerField(sinceEpochMs))
                }
            }
        }
    }

    private fun parseIncrementalDocument(document: JsonObject, tableName: String): SyncRecord? {
        val fields = document["fields"]?.jsonObject ?: return null
        val payload = parseFields(fields)
        val entityType = when (tableName) {
            "lesson_instances" -> SyncEntityType.LessonInstance
            "schedule_replacements" -> SyncEntityType.ScheduleReplacement
            else -> return null
        }
        val entityId = payload[FirestoreSyncSupport.FIELD_ENTITY_ID]?.toLongOrNull()
            ?: documentDocumentId(document)?.toLongOrNull()
            ?: return null
        val updatedAt = payload[FirestoreSyncSupport.FIELD_UPDATED_AT]?.toLongOrNull() ?: 0L
        return SyncRecord(
            entityType = entityType,
            entityId = entityId,
            payload = payload,
            updatedAtEpochMs = updatedAt,
            isPendingLocal = false,
        )
    }

    private fun documentDocumentId(document: JsonObject): String? {
        val name = document["name"]?.jsonPrimitive?.content ?: return null
        return name.substringAfterLast('/')
    }

    private fun parseFields(fields: JsonObject?): Map<String, String?> {
        if (fields == null) return emptyMap()
        return fields.mapValues { (_, value) -> readFieldValue(value) }
    }

    private fun readFieldValue(element: JsonElement): String? {
        val obj = element.jsonObject
        obj["stringValue"]?.jsonPrimitive?.content?.let { return it }
        obj["integerValue"]?.jsonPrimitive?.content?.let { return it }
        obj["booleanValue"]?.jsonPrimitive?.content?.let { return it }
        return null
    }

    private fun stringField(value: String): JsonObject = buildJsonObject {
        put("stringValue", JsonPrimitive(value))
    }

    private fun integerField(value: Long): JsonObject = buildJsonObject {
        put("integerValue", JsonPrimitive(value.toString()))
    }

    private fun parseFirestoreError(body: String): String {
        val message = runCatching {
            val json = firestoreJson.parseToJsonElement(body).jsonObject
            json["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()
        return message ?: "Ошибка Firestore REST API"
    }
}

private typealias JsonObjectBuilder = kotlinx.serialization.json.JsonObjectBuilder

private inline fun buildJsonObject(builder: JsonObjectBuilder.() -> Unit): JsonObject =
    kotlinx.serialization.json.buildJsonObject(builder)

private fun JsonObjectBuilder.putJsonObject(key: String, builder: JsonObjectBuilder.() -> Unit) {
    put(key, buildJsonObject(builder))
}
