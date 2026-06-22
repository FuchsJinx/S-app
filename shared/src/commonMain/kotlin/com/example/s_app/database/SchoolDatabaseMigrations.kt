package com.example.s_app.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

fun SqlDriver.migrateSchoolDatabaseSchema() {
    ensureTimetableCellsWeekParityColumn()
    ensureSyncMetadataTable()
}

private fun SqlDriver.ensureSyncMetadataTable() {
    if (hasTable("sync_metadata")) return
    execute(
        identifier = null,
        sql = """
            CREATE TABLE sync_metadata (
                meta_key TEXT NOT NULL PRIMARY KEY,
                meta_value TEXT NOT NULL
            )
        """.trimIndent(),
        parameters = 0,
    )
}

private fun SqlDriver.hasTable(table: String): Boolean {
    var found = false
    executeQuery(
        identifier = null,
        sql = "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
        mapper = { cursor ->
            found = cursor.next().value
            QueryResult.Unit
        },
        parameters = 1,
        binders = {
            bindString(0, table)
        },
    )
    return found
}

private fun SqlDriver.ensureTimetableCellsWeekParityColumn() {
    if (hasTableColumn("timetable_cells", "week_parity")) return
    execute(
        identifier = null,
        sql = "ALTER TABLE timetable_cells ADD COLUMN week_parity TEXT NOT NULL DEFAULT 'every'",
        parameters = 0,
    )
}

private fun SqlDriver.hasTableColumn(table: String, column: String): Boolean {
    var found = false
    executeQuery(
        identifier = null,
        sql = "PRAGMA table_info($table)",
        mapper = { cursor ->
            while (cursor.next().value) {
                if (cursor.getString(1) == column) {
                    found = true
                }
            }
            QueryResult.Unit
        },
        parameters = 0,
    )
    return found
}
