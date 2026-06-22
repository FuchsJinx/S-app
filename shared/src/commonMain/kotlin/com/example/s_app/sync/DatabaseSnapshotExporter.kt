package com.example.s_app.sync

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.example.s_app.database.SCHOOL_SNAPSHOT_TABLES
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

object DatabaseSnapshotExporter {
    private val exportTables = SCHOOL_SNAPSHOT_TABLES

    /** ~900 КБ с запасом под обёртку Firestore. */
    private const val MAX_CHUNK_CHARS = 750_000

    fun exportAllTables(driver: SqlDriver, updatedAtEpochMs: Long): List<SyncRecord> {
        val snapshots = exportTables.flatMap { tableName ->
            exportTableSnapshots(driver, tableName, updatedAtEpochMs)
        }
        val meta = buildMetaRecord(
            updatedAtEpochMs = updatedAtEpochMs,
            exportedTables = exportTables.filter { countRows(driver, it) > 0L },
        )
        return snapshots + meta
    }

    fun estimateBootstrapOperations(driver: SqlDriver): Int {
        val nonEmptyTables = exportTables.count { countRows(driver, it) > 0L }
        return nonEmptyTables + 1
    }

    private fun buildMetaRecord(updatedAtEpochMs: Long, exportedTables: List<String>): SyncRecord =
        SyncRecord(
            entityType = SyncEntityType.TableSnapshot,
            entityId = 0L,
            payload = mapOf(
                FirestoreSyncSupport.FIELD_TABLE_NAME to FirestoreSyncSupport.META_TABLE,
                "row_count" to exportedTables.size.toString(),
                "tables_list" to exportedTables.joinToString(","),
                "schema_version" to "2",
            ),
            updatedAtEpochMs = updatedAtEpochMs,
            isPendingLocal = true,
            forceOverwrite = true,
        )

    private fun exportTableSnapshots(
        driver: SqlDriver,
        tableName: String,
        updatedAtEpochMs: Long,
    ): List<SyncRecord> {
        val columns = readColumnNames(driver, tableName)
        if (columns.isEmpty()) return emptyList()
        val rows = readAllRows(driver, tableName, columns)
        if (rows.isEmpty()) return emptyList()

        val chunks = chunkRows(columns, rows)
        return chunks.mapIndexed { index, chunkData ->
            SyncRecord(
                entityType = SyncEntityType.TableSnapshot,
                entityId = stableTableId(tableName) + index,
                payload = buildMap {
                    put(FirestoreSyncSupport.FIELD_TABLE_NAME, tableName)
                    put("row_count", rows.size.toString())
                    put("rows_data", chunkData)
                    if (chunks.size > 1) {
                        put("chunk_index", index.toString())
                        put("chunk_count", chunks.size.toString())
                    }
                },
                updatedAtEpochMs = updatedAtEpochMs,
                isPendingLocal = true,
                forceOverwrite = true,
            )
        }
    }

    private fun chunkRows(columns: List<String>, rows: List<List<String?>>): List<String> {
        val result = mutableListOf<String>()
        var batch = mutableListOf<List<String?>>()
        for (row in rows) {
            batch += row
            val candidate = buildCompactJson(columns, batch)
            if (candidate.length > MAX_CHUNK_CHARS && batch.size > 1) {
                batch.removeAt(batch.lastIndex)
                result += buildCompactJson(columns, batch)
                batch = mutableListOf(row)
            }
        }
        if (batch.isNotEmpty()) {
            result += buildCompactJson(columns, batch)
        }
        return result.ifEmpty { listOf(buildCompactJson(columns, emptyList())) }
    }

    /** Компактный формат: {"c":["col1","col2"],"d":[["v1","v2"],...]} */
    private fun buildCompactJson(columns: List<String>, rows: List<List<String?>>): String =
        buildJsonObject {
            put(
                "c",
                buildJsonArray {
                    columns.forEach { add(JsonPrimitive(it)) }
                },
            )
            put(
                "d",
                buildJsonArray {
                    rows.forEach { row ->
                        add(
                            buildJsonArray {
                                row.forEach { value ->
                                    add(
                                        when (value) {
                                            null -> JsonNull
                                            else -> JsonPrimitive(value)
                                        },
                                    )
                                }
                            },
                        )
                    }
                },
            )
        }.toString()

    private fun readAllRows(driver: SqlDriver, tableName: String, columns: List<String>): List<List<String?>> {
        val rows = mutableListOf<List<String?>>()
        driver.executeQuery(
            identifier = null,
            sql = "SELECT * FROM $tableName",
            mapper = { cursor ->
                while (cursor.next().value) {
                    rows += columns.indices.map { index -> cursorValueAsString(cursor, index) }
                }
                QueryResult.Unit
            },
            parameters = 0,
        )
        return rows
    }

    private fun readColumnNames(driver: SqlDriver, tableName: String): List<String> {
        val columns = mutableListOf<String>()
        driver.executeQuery(
            identifier = null,
            sql = "PRAGMA table_info($tableName)",
            mapper = { cursor ->
                while (cursor.next().value) {
                    columns += cursor.getString(1) ?: continue
                }
                QueryResult.Unit
            },
            parameters = 0,
        )
        return columns
    }

    private fun countRows(driver: SqlDriver, tableName: String): Long {
        var count = 0L
        driver.executeQuery(
            identifier = null,
            sql = "SELECT COUNT(*) FROM $tableName",
            mapper = { cursor ->
                if (cursor.next().value) {
                    count = cursor.getLong(0) ?: 0L
                }
                QueryResult.Unit
            },
            parameters = 0,
        )
        return count
    }

    private fun cursorValueAsString(cursor: app.cash.sqldelight.db.SqlCursor, index: Int): String? {
        cursor.getString(index)?.let { return it }
        cursor.getBytes(index)?.let { return it.decodeToString() }
        cursor.getLong(index)?.let { return it.toString() }
        cursor.getDouble(index)?.let { return it.toString() }
        return null
    }

    private fun stableTableId(tableName: String): Long =
        tableName.hashCode().toLong() and 0x7FFFFFFFFFFFFFFFL
}
