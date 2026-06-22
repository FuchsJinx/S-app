package com.example.s_app.database

import app.cash.sqldelight.db.SqlDriver
import com.example.s_app.PasswordHasher

fun SchoolDatabase.bootstrap(driver: SqlDriver) {
    driver.migrateSchoolDatabaseSchema()
    if (shouldResetSchoolDatabase()) {
        driver.wipeSchoolDatabase()
        if (!prefersRemoteSeedOnFirstLaunch() || allowLocalSeedOverride()) {
            seedBulkData()
        }
        return
    }
    val hasUsers = schoolDatabaseQueries.selectAllUsers().executeAsList().isNotEmpty()
    if (!hasUsers && (!prefersRemoteSeedOnFirstLaunch() || allowLocalSeedOverride())) {
        seedBulkData()
        return
    }
    if (hasUsers) {
        ensureDemoPasswordHashes()
    }
}

fun SchoolDatabase.ensureLocalSeedIfEmpty() {
    if (schoolDatabaseQueries.selectAllUsers().executeAsList().isEmpty()) {
        seedBulkData()
        ensureDemoPasswordHashes()
    }
}

private fun SchoolDatabase.ensureDemoPasswordHashes() {
    val demoAccounts = listOf(
        Triple("admin", "admin123", 1L),
        Triple("teacher", "teacher123", 2L),
        Triple("petrov.as", "teacher123", 2L),
        Triple("student", "student123", 3L),
        Triple("kuznetsova.ai", "student123", 3L),
        Triple("orlova.sd", "student123", 3L),
        Triple("parent", "parent123", 4L),
    )
    if (schoolDatabaseQueries.selectAuthUser("parent").executeAsOneOrNull() == null) {
        schoolDatabaseQueries.insertAuthUserIgnore(
            user_surname = "Кузнецова",
            user_name = "Елена",
            patronymic_user = "Игоревна",
            phone_user = "+79992222222",
            email_user = "parent.kuznetsova@school.local",
            login = "parent",
            password_hash = PasswordHasher.hashPassword("parent123"),
            role_id = 4L,
            is_active = true,
        )
    }
    demoAccounts.forEach { (login, password, roleId) ->
        val user = schoolDatabaseQueries.selectAuthUser(login).executeAsOneOrNull() ?: return@forEach
        if (!PasswordHasher.verifyPassword(password, user.password_hash)) {
            schoolDatabaseQueries.updateAuthUserByLogin(
                password_hash = PasswordHasher.hashPassword(password),
                role_id = roleId,
                is_active = true,
                login = login,
            )
        }
    }
}

fun SchoolDatabase.recreateDatabase(driver: SqlDriver) {
    driver.wipeSchoolDatabase()
    seedBulkData()
}
