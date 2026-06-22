package com.example.s_app.database

import app.cash.sqldelight.driver.native.NativeSqliteDriver

actual fun createAuthDatabase(): SchoolDatabase {
    val driver = NativeSqliteDriver(SchoolDatabase.Schema, "school.db")
    return SchoolDatabase(driver).also {
        schoolSqlDriver = driver
        it.bootstrap(driver)
    }
}
