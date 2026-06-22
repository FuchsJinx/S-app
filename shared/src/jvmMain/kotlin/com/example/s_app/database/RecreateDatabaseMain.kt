package com.example.s_app.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File

/**
 * Утилита пересоздания файла БД с полным набором демо-данных.
 *
 * Запуск:
 *   .\gradlew.bat :shared:recreateDatabase
 */
fun main() {
    val dbDir = File(System.getProperty("user.home"), ".s-app")
    dbDir.mkdirs()
    val dbFile = File(dbDir, "school.db")
    if (dbFile.exists()) {
        dbFile.delete()
        println("Удалён файл: ${dbFile.absolutePath}")
    }
    val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
    SchoolDatabase.Schema.create(driver)
    val database = SchoolDatabase(driver)
    database.recreateDatabase(driver)
    val q = database.schoolDatabaseQueries
    println("База данных пересоздана: ${dbFile.absolutePath}")
    println("  ролей: ${q.selectAllRoles().executeAsList().size}")
    println("  пользователей: ${q.selectAllUsers().executeAsList().size}")
    println("  учителей: ${q.selectAllTeachers().executeAsList().size}")
    println("  учеников: ${q.countStudents().executeAsOne()}")
    println("  классов: ${q.selectAllClasses().executeAsList().size}")
    println("  предметов: ${q.selectAllSubjects().executeAsList().size}")
    println("  кабинетов: ${q.selectAllRooms().executeAsList().size}")
    println("  ячеек расписания: ${q.countTimetableCells().executeAsOne()}")
    println("  записей журнала: ${q.selectLessonInstancesByDate("2026-06-10").executeAsList().size} (на 2026-06-10)")
}
