package com.example.s_app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedCommonTest {

    @Test
    fun sqlSchemaContainsCoreTables() {
        val schema = SchoolSqlDelightSchema.statements.joinToString("\n")

        assertTrue("CREATE TABLE users" in schema)
        assertTrue("CREATE TABLE schedule_cells" in schema)
        assertTrue("CREATE TABLE grade_records" in schema)
        assertTrue("CREATE TABLE sync_operations" in schema)
    }

    @Test
    fun authRestrictsModulesByRole() {
        val app = SchoolApp.createDemo()
        val student = app.auth.login("user-student")

        assertNotNull(student)
        assertTrue(ModuleKey.Schedule in student.modules)
        assertTrue(ModuleKey.Admin !in student.modules)
    }

    @Test
    fun teacherCanUpdateJournalAndCreateSyncOperation() {
        val app = SchoolApp.createDemo()
        val lesson = app.database.snapshot().lessons.first()
        val student = app.database.snapshot().students.first()

        app.journal.setGrade(lesson.id, student.id, 5, "Контрольная работа")
        app.journal.markAttendance(lesson.id, student.id, AttendanceStatus.Present)

        val journal = app.journal.journalForStudent(student.id)
        assertEquals(5, journal.grades.first { it.lessonOnDateId == lesson.id }.value)
        assertEquals(2, app.database.pendingSyncOperations().size)
    }

    @Test
    fun syncFlushesPendingOperations() {
        val app = SchoolApp.createDemo()
        val lesson = app.database.snapshot().lessons.first()
        val student = app.database.snapshot().students.first()

        app.journal.setGrade(lesson.id, student.id, 4, "Ответ у доски")
        val status = app.sync.synchronize()

        assertEquals(0, status.pendingOperations)
        assertEquals(0, app.database.pendingSyncOperations().size)
    }

    @Test
    fun reportsUseJournalData() {
        val app = SchoolApp.createDemo()
        val performance = app.analytics.classPerformance()
        val adminSummary = app.admin.directorySummary()

        assertTrue(performance.isNotEmpty())
        assertTrue(performance.any { it.gradeCount > 0 })
        assertEquals(3, adminSummary.users)
    }
}