package com.example.s_app

import com.example.s_app.database.SCHOOL_INCREMENTAL_SYNC_TABLES
import com.example.s_app.database.SCHOOL_SNAPSHOT_TABLES
import com.example.s_app.database.requireSchoolSqlDriver
import com.example.s_app.sync.DatabaseSnapshotImporter
import com.example.s_app.sync.FirestoreSyncSupport
import com.example.s_app.sync.SyncEntityType
import com.example.s_app.sync.SyncRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncSnapshotIsolationTest {

    @Test
    fun lessonInstancesExcludedFromSnapshotTables() {
        assertFalse("lesson_instances" in SCHOOL_SNAPSHOT_TABLES)
        assertFalse("schedule_replacements" in SCHOOL_SNAPSHOT_TABLES)
        assertTrue("lesson_instances" in SCHOOL_INCREMENTAL_SYNC_TABLES)
    }

    @Test
    fun staleSnapshotImportDoesNotWipeLocalGrades() {
        val app = SchoolApp.createDemo()
        val weekdays = app.journalSql.loadScheduledWeekdays(1, 1)
        var lessonDate = todayIsoDate()
        repeat(21) { offset ->
            val candidate = shiftIsoDate(todayIsoDate(), -offset)
            if (!isFutureDate(candidate) && isoWeekdayMonFirst(candidate) in weekdays) {
                lessonDate = candidate
                return@repeat
            }
        }
        app.journalSql.upsertJournalEntry(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            grade = 5L,
            attendance = true,
            comment = "Локальная оценка",
            homework = null,
        )
        val before = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        assertEquals(5L, before.entries[1L to lessonDate]?.gradeValue)

        DatabaseSnapshotImporter.applySnapshots(
            requireSchoolSqlDriver(),
            listOf(buildStaleLessonInstanceSnapshot(lessonDate, gradeValue = null)),
        )

        val after = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        assertEquals(5L, after.entries[1L to lessonDate]?.gradeValue)
    }

    private fun shiftIsoDate(isoDate: String, days: Int): String {
        val parts = isoDate.split("-").map { it.toInt() }
        var y = parts[0]
        var m = parts[1]
        var d = parts[2] + days
        while (d < 1) {
            m -= 1
            if (m < 1) { m = 12; y -= 1 }
            d += daysInMonth(y, m)
        }
        while (d > daysInMonth(y, m)) {
            d -= daysInMonth(y, m)
            m += 1
            if (m > 12) { m = 1; y += 1 }
        }
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun buildStaleLessonInstanceSnapshot(lessonDate: String, gradeValue: Long?): SyncRecord {
        val columns = listOf(
            "lesson_instance_id", "timetable_cell_id", "lesson_type_id", "lesson_date",
            "lesson_topic", "student_id", "grade_value", "attendance_value",
            "grade_comment", "description_homework", "due_date_homework", "sync_status",
        )
        val row = listOf(
            "1", "1", "1", lessonDate, "Тема", "1",
            gradeValue?.toString(), "1", null, null, null, "synced",
        )
        val json = buildString {
            append("""{"c":""")
            append(columns.joinToString(prefix = "[", postfix = "]") { "\"$it\"" })
            append(""","d":[[""")
            append(row.joinToString("\",\""))
            append("\"]]}")
        }
        return SyncRecord(
            entityType = SyncEntityType.TableSnapshot,
            entityId = 1L,
            payload = mapOf(
                FirestoreSyncSupport.FIELD_TABLE_NAME to "lesson_instances",
                "rows_data" to json,
            ),
            updatedAtEpochMs = 0L,
            isPendingLocal = false,
        )
    }
}
