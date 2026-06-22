package com.example.s_app.sync

internal object FirestoreSyncSupport {
    const val TABLE_COLLECTION_PREFIX = "school_tbl_"
    const val META_COLLECTION = "school_meta"
    const val SNAPSHOT_DOCUMENT_ID = "_snapshot"
    const val META_STATUS_DOCUMENT_ID = "status"

    const val FIELD_ENTITY_TYPE = "entity_type"
    const val FIELD_ENTITY_ID = "entity_id"
    const val FIELD_UPDATED_AT = "updated_at"
    const val FIELD_TABLE_NAME = "table_name"

    val PAYLOAD_KEYS = listOf(
        "timetable_cell_id",
        "lesson_date",
        "student_id",
        "grade_value",
        "attendance_value",
        "grade_comment",
        "description_homework",
        "due_date_homework",
        "replacement_date",
        "replacement_kind",
        "replacement_teacher_id",
        "replacement_subject_id",
        "room_id",
    )

    fun collectionForTable(tableName: String): String = when (tableName) {
        META_TABLE -> META_COLLECTION
        else -> "$TABLE_COLLECTION_PREFIX$tableName"
    }

    fun tableNameForCollection(collectionId: String): String? = when {
        collectionId == META_COLLECTION -> META_TABLE
        collectionId.startsWith(TABLE_COLLECTION_PREFIX) ->
            collectionId.removePrefix(TABLE_COLLECTION_PREFIX)
        else -> null
    }

    fun hasPayloadConflict(remotePayload: Map<String, String?>, local: SyncRecord): Boolean =
        PAYLOAD_KEYS.any { remotePayload[it] != local.payload[it] }

    fun summarizePayload(payload: Map<String, String?>): String {
        val grade = payload["grade_value"] ?: "—"
        val attendance = if (payload["attendance_value"] == "1") "присутствовал" else "отсутствовал"
        return "оценка $grade, $attendance"
    }

    fun entityTypeFromKey(key: String): SyncEntityType? = when (key) {
        SyncEntityType.LessonInstance.firestoreKey -> SyncEntityType.LessonInstance
        SyncEntityType.ScheduleReplacement.firestoreKey -> SyncEntityType.ScheduleReplacement
        SyncEntityType.TableSnapshot.firestoreKey -> SyncEntityType.TableSnapshot
        else -> null
    }

    const val META_TABLE = "__meta__"

    private const val DOC_KEY_SEP = "|"

    fun lessonInstanceDocumentId(payload: Map<String, String?>): String? {
        val cell = payload["timetable_cell_id"] ?: return null
        val date = payload["lesson_date"] ?: return null
        val student = payload["student_id"] ?: return null
        return listOf(cell, date, student).joinToString(DOC_KEY_SEP)
    }

    fun scheduleReplacementDocumentId(payload: Map<String, String?>): String? {
        val date = payload["replacement_date"] ?: return null
        val cell = payload["timetable_cell_id"] ?: return null
        val kind = payload["replacement_kind"] ?: return null
        return listOf(date, cell, kind).joinToString(DOC_KEY_SEP)
    }

    fun parseLessonInstanceDocumentId(documentId: String): Triple<Long, String, Long>? {
        val parts = documentId.split(DOC_KEY_SEP)
        if (parts.size != 3) return null
        val cell = parts[0].toLongOrNull() ?: return null
        val student = parts[2].toLongOrNull() ?: return null
        return Triple(cell, parts[1], student)
    }

    fun parseScheduleReplacementDocumentId(documentId: String): Triple<String, Long, String>? {
        val parts = documentId.split(DOC_KEY_SEP)
        if (parts.size != 3) return null
        val cell = parts[1].toLongOrNull() ?: return null
        return Triple(parts[0], cell, parts[2])
    }
}

internal fun SyncRecord.remoteCollection(): String = when (entityType) {
    SyncEntityType.TableSnapshot ->
        FirestoreSyncSupport.collectionForTable(payload[FirestoreSyncSupport.FIELD_TABLE_NAME].orEmpty())
    SyncEntityType.LessonInstance ->
        FirestoreSyncSupport.collectionForTable("lesson_instances")
    SyncEntityType.ScheduleReplacement ->
        FirestoreSyncSupport.collectionForTable("schedule_replacements")
}

internal fun SyncRecord.remoteDocumentId(): String = when (entityType) {
    SyncEntityType.TableSnapshot -> {
        if (payload[FirestoreSyncSupport.FIELD_TABLE_NAME] == FirestoreSyncSupport.META_TABLE) {
            FirestoreSyncSupport.META_STATUS_DOCUMENT_ID
        } else {
            val chunk = payload["chunk_index"]?.toIntOrNull()
            if (chunk != null) "${FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID}_$chunk"
            else FirestoreSyncSupport.SNAPSHOT_DOCUMENT_ID
        }
    }
    SyncEntityType.LessonInstance ->
        FirestoreSyncSupport.lessonInstanceDocumentId(payload) ?: entityId.toString()
    SyncEntityType.ScheduleReplacement ->
        FirestoreSyncSupport.scheduleReplacementDocumentId(payload) ?: entityId.toString()
}

/** Ключ вида `school_tbl_users/_snapshot` для логов и markAccepted. */
internal fun SyncRecord.acceptanceKey(): String = "${remoteCollection()}/${remoteDocumentId()}"
