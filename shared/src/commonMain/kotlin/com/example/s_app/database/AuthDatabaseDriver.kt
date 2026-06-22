package com.example.s_app.database

import app.cash.sqldelight.db.SqlDriver

lateinit var schoolSqlDriver: SqlDriver

fun requireSchoolSqlDriver(): SqlDriver {
    check(::schoolSqlDriver.isInitialized) {
        "SQL driver не инициализирован. Сначала вызовите createAuthDatabase()."
    }
    return schoolSqlDriver
}
