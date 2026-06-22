package com.example.s_app.database

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

lateinit var appContext: Context

fun initAndroidDatabase(context: Context) {
    appContext = context.applicationContext
}

actual fun createAuthDatabase(): SchoolDatabase {
    check(::appContext.isInitialized) {
        "Вызовите initAndroidDatabase(context) в MainActivity до использования приложения"
    }
    val driver = AndroidSqliteDriver(
        schema = SchoolDatabase.Schema,
        context = appContext,
        name = "school.db",
    )
    return SchoolDatabase(driver).also {
        schoolSqlDriver = driver
        it.bootstrap(driver)
    }
}
