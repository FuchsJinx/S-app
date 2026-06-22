package com.example.s_app

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.example.s_app.database.SchoolDatabase as SqlDelightSchoolDatabase
import com.example.s_app.database.migrateSchoolDatabaseSchema
import com.example.s_app.database.seedInitialData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedLogicDesktopTest {

    @Test
    fun createsSqlDelightDatabaseAndSeedsInitialData() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SqlDelightSchoolDatabase.Schema.create(driver)
        val database = SqlDelightSchoolDatabase(driver)

        database.seedInitialData()

        assertEquals(4, database.schoolDatabaseQueries.selectAllRoles().executeAsList().size)
        assertTrue(database.schoolDatabaseQueries.selectAllUsers().executeAsList().size >= 100)
        assertTrue(database.schoolDatabaseQueries.selectAllSubjects().executeAsList().size >= 25)
        val juneJournal = database.schoolDatabaseQueries
            .selectLessonInstancesByClassAndSubject(1, 1, "2026-06-08", "2026-06-17")
            .executeAsList()
        assertTrue(juneJournal.isNotEmpty())
        assertNotNull(database.schoolDatabaseQueries.selectCurrentAcademicYear().executeAsOneOrNull())
        assertTrue(database.schoolDatabaseQueries.selectTimetableByVersion(1).executeAsList().isNotEmpty())
    }

    @Test
    fun migratesLegacyDatabaseWithoutWeekParityColumn() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.execute(
            identifier = null,
            sql = """
                CREATE TABLE timetable_cells (
                    timetable_cell_id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                    timetable_slot_id INTEGER NOT NULL,
                    study_group_id INTEGER NOT NULL,
                    subject_id INTEGER NOT NULL,
                    teacher_id INTEGER NOT NULL,
                    room_id INTEGER NOT NULL,
                    event_type TEXT NOT NULL,
                    cell_note TEXT
                )
            """.trimIndent(),
            parameters = 0,
        )
        driver.migrateSchoolDatabaseSchema()
        val database = SqlDelightSchoolDatabase(driver)
        database.schoolDatabaseQueries.insertTimetableCellCrud(
            timetable_slot_id = 1L,
            study_group_id = 1L,
            subject_id = 1L,
            teacher_id = 1L,
            room_id = 1L,
            event_type = "regular",
            cell_note = null,
            week_parity = "numerator",
        )
        driver.executeQuery(
            identifier = null,
            sql = "SELECT week_parity FROM timetable_cells LIMIT 1",
            mapper = { cursor ->
                cursor.next()
                assertEquals("numerator", cursor.getString(0))
                app.cash.sqldelight.db.QueryResult.Unit
            },
            parameters = 0,
        )
    }
}