package com.example.s_app.database

import app.cash.sqldelight.db.SqlDriver

fun SqlDriver.wipeSchoolDatabase() {
    execute(null, "PRAGMA foreign_keys = OFF", 0)
    SCHOOL_TABLE_WIPE_ORDER.forEach { table ->
        execute(null, "DELETE FROM $table", 0)
    }
    execute(null, "DELETE FROM sqlite_sequence", 0)
    execute(null, "PRAGMA foreign_keys = ON", 0)
}

fun shouldResetSchoolDatabase(): Boolean =
    System.getProperty("sapp.reset.db") == "true"
