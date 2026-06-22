package com.example.s_app.sync

import app.cash.sqldelight.db.SqlDriver
import com.example.s_app.database.SCHOOL_SNAPSHOT_TABLES
import com.example.s_app.database.SCHOOL_TABLE_INSERT_ORDER
import com.example.s_app.database.SCHOOL_TABLE_WIPE_ORDER
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object DatabaseSnapshotImporter {
    private val snapshotJson = Json { ignoreUnknownKeys = true }

    private const val INSERT_BATCH_SIZE = 200

    fun applySnapshots(driver: SqlDriver, snapshots: List<SyncRecord>): Int {
        val tableSnapshots = snapshots
            .filter { it.entityType == SyncEntityType.TableSnapshot }
            .filter { it.payload[FirestoreSyncSupport.FIELD_TABLE_NAME] != FirestoreSyncSupport.META_TABLE }
            .groupBy { it.payload[FirestoreSyncSupport.FIELD_TABLE_NAME].orEmpty() }
            .filterKeys { it.isNotBlank() && it in SCHOOL_SNAPSHOT_TABLES }

        if (tableSnapshots.isEmpty()) return 0

        driver.execute(null, "PRAGMA foreign_keys = OFF", 0)
        driver.execute(null, "BEGIN IMMEDIATE", 0)
        try {
            SCHOOL_TABLE_WIPE_ORDER.filter { it in tableSnapshots.keys }.forEach { tableName ->
                driver.execute(null, "DELETE FROM $tableName", 0)
            }

            var importedRows = 0
            SCHOOL_TABLE_INSERT_ORDER.filter { it in tableSnapshots.keys }.forEach { tableName ->
                val chunks = tableSnapshots.getValue(tableName).sortedBy { chunkIndex(it) }
                val allRows = mutableListOf<List<String?>>()
                var columns = emptyList<String>()
                chunks.forEach { chunk ->
                    val rowsData = chunk.payload["rows_data"] ?: return@forEach
                    val (chunkColumns, rows) = parseCompactRows(rowsData)
                    if (chunkColumns.isEmpty()) return@forEach
                    if (columns.isEmpty()) columns = chunkColumns
                    allRows += rows
                }
                if (columns.isNotEmpty() && allRows.isNotEmpty()) {
                    importedRows += insertRowsBatched(driver, tableName, columns, allRows)
                }
            }
            driver.execute(null, "COMMIT", 0)
            repairImportedNulls(driver)
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            return importedRows
        } catch (error: Throwable) {
            driver.execute(null, "ROLLBACK", 0)
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            throw error
        }
    }

    private fun chunkIndex(record: SyncRecord): Int =
        record.payload["chunk_index"]?.toIntOrNull() ?: 0

    private fun parseCompactRows(rowsData: String): Pair<List<String>, List<List<String?>>> {
        val root = snapshotJson.parseToJsonElement(rowsData).jsonObject
        val columns = root["c"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        val rows = root["d"]?.jsonArray?.map { rowElement ->
            rowElement.jsonArray.map { cell ->
                when (cell) {
                    is JsonNull -> null
                    else -> runCatching { cell.jsonPrimitive.content }.getOrNull()
                }
            }
        }.orEmpty()
        return columns to rows
    }

    private fun insertRowsBatched(
        driver: SqlDriver,
        tableName: String,
        columns: List<String>,
        rows: List<List<String?>>,
    ): Int {
        val columnList = columns.joinToString(", ")
        rows.chunked(INSERT_BATCH_SIZE).forEach { batch ->
            val valuesSql = batch.joinToString(", ") { row ->
                val normalized = columns.indices.map { index -> row.getOrNull(index) }
                "(${normalized.joinToString(", ") { sqlLiteral(it) }})"
            }
            driver.execute(
                identifier = null,
                sql = "INSERT OR REPLACE INTO $tableName ($columnList) VALUES $valuesSql",
                parameters = 0,
            )
        }
        return rows.size
    }

    /** Пустая строка из старых снимков трактуется как SQL NULL (важно для enrolled_to). */
    private fun sqlLiteral(value: String?): String = when {
        value == null || value.isEmpty() -> "NULL"
        else -> "'${value.replace("'", "''")}'"
    }

    private fun repairImportedNulls(driver: SqlDriver) {
        driver.execute(null, "UPDATE student_enrollments SET enrolled_to = NULL WHERE enrolled_to = ''", 0)
    }
}
