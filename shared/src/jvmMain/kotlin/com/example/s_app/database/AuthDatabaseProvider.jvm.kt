package com.example.s_app.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File

actual fun createAuthDatabase(): SchoolDatabase {
    val useInMemory = System.getProperty("sapp.test.db") == "true"
    val driver = if (useInMemory) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { SchoolDatabase.Schema.create(it) }
    } else {
        val dbDir = File(System.getProperty("user.home"), ".s-app")
        dbDir.mkdirs()
        val dbFile = File(dbDir, "school.db")
        if (shouldResetSchoolDatabase() && dbFile.exists()) {
            dbFile.delete()
        }
        val isNewDatabase = !dbFile.exists() || dbFile.length() == 0L
        JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}").also { jdbcDriver ->
            if (isNewDatabase) {
                SchoolDatabase.Schema.create(jdbcDriver)
            }
        }
    }
    return SchoolDatabase(driver).also {
        schoolSqlDriver = driver
        it.bootstrap(driver)
    }
}
