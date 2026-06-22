package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

data class AttendanceGroup(
    val id: Long,
    val label: String,
)

data class AttendanceStudentRow(
    val id: Long,
    val fullName: String,
)

data class AttendanceMonthlyGrid(
    val students: List<AttendanceStudentRow>,
    val daysInMonth: Int,
    /** null — нет занятий в этот день; иначе число пропущенных уроков */
    val missedCounts: Map<Pair<Long, Int>, Int?>,
)

data class AttendanceLessonRow(
    val timetableCellId: Long,
    val lessonNumber: Int,
    val subjectName: String,
    val teacherName: String,
    val timeLabel: String,
    val lessonInstanceId: Long?,
    val present: Boolean,
    val absenceReason: String?,
)

data class AttendanceDayDetail(
    val studentId: Long,
    val date: String,
    val lessons: List<AttendanceLessonRow>,
)

private data class StudentDayInstance(
    val lessonInstanceId: Long,
    val attendanceValue: Boolean,
    val gradeComment: String?,
    val subjectId: Long,
)

class AttendanceSqlService(
    private val database: SqlSchoolDatabase,
) {
    data class MonthYear(val month: Int, val year: Int)

    fun defaultMonthYear(): MonthYear {
        val latest = database.schoolDatabaseQueries.selectLatestLessonMonthYear().executeAsOneOrNull()
        if (latest?.year != null && latest.month != null) {
            return MonthYear(latest.month.toInt(), latest.year.toInt())
        }
        val academicYear = database.schoolDatabaseQueries.selectCurrentAcademicYear().executeAsOneOrNull()
        val fallbackYear = academicYear?.start_date?.substringBefore("-")?.toIntOrNull() ?: 2026
        return MonthYear(9, fallbackYear)
    }

    fun availableYears(): List<Int> {
        val range = database.schoolDatabaseQueries.selectAcademicYearYears().executeAsOneOrNull()
        if (range?.start_year != null && range.end_year != null) {
            return (range.start_year.toInt()..range.end_year.toInt()).toList()
        }
        return listOf(defaultMonthYear().year)
    }

    fun loadGroups(): List<AttendanceGroup> =
        database.schoolDatabaseQueries.selectAllClasses().executeAsList().map {
            AttendanceGroup(
                id = it.class_id,
                label = "${it.parallel}${it.class_letter}",
            )
        }

    fun loadMonthlyGrid(classId: Long, month: Int, year: Int): AttendanceMonthlyGrid {
        val students = loadStudents(classId)
        val daysInMonth = daysInMonth(year, month)
        val missedCounts = mutableMapOf<Pair<Long, Int>, Int?>()
        students.forEach { student ->
            for (day in 1..daysInMonth) {
                val date = isoDate(year, month, day)
                val lessons = loadDayDetail(classId, student.id, date).lessons
                missedCounts[student.id to day] = missedCountFromLessons(lessons)
            }
        }

        return AttendanceMonthlyGrid(
            students = students,
            daysInMonth = daysInMonth,
            missedCounts = missedCounts,
        )
    }

    fun missedCountFromLessons(lessons: List<AttendanceLessonRow>): Int? = when {
        lessons.isEmpty() -> null
        else -> lessons.count { !it.present }
    }

    fun loadDayDetail(classId: Long, studentId: Long, date: String): AttendanceDayDetail {
        val weekday = isoWeekdayMonFirst(date)
        val rows = database.schoolDatabaseQueries
            .selectClassLessonsForStudentDate(date, studentId, classId, weekday.toLong())
            .executeAsList()
        val instancesBySubject = database.schoolDatabaseQueries
            .selectLessonInstancesForStudentClassDate(studentId, date, classId) {
                    lessonInstanceId,
                    _,
                    attendanceValue,
                    gradeComment,
                    subjectId,
                ->
                StudentDayInstance(
                    lessonInstanceId = lessonInstanceId,
                    attendanceValue = attendanceValue,
                    gradeComment = gradeComment,
                    subjectId = subjectId,
                )
            }
            .executeAsList()
            .groupBy { it.subjectId }

        val lessons = rows
            .groupBy { it.timetable_cell_id }
            .map { (_, items) ->
                val row = items.first()
                val joinedInstances = items.filter { it.lesson_instance_id != null }
                val subjectInstances = instancesBySubject[row.subject_id].orEmpty()
                val absent = joinedInstances.any { it.attendance_value == false } ||
                    subjectInstances.any { !it.attendanceValue }
                val present = !absent
                val reason = joinedInstances.firstOrNull { it.attendance_value == false }?.grade_comment
                    ?: subjectInstances.firstOrNull { !it.attendanceValue }?.gradeComment
                AttendanceLessonRow(
                    timetableCellId = row.timetable_cell_id,
                    lessonNumber = row.lesson_number.toInt(),
                    subjectName = row.subject_name,
                    teacherName = listOf(row.user_surname, row.user_name, row.patronymic_user)
                        .filterNotNull()
                        .joinToString(" "),
                    timeLabel = formatTimeRange(row.start_time, row.end_time, row.lesson_number.toInt()),
                    lessonInstanceId = joinedInstances.firstOrNull()?.lesson_instance_id
                        ?: subjectInstances.firstOrNull()?.lessonInstanceId,
                    present = present,
                    absenceReason = if (!present) reason else null,
                )
            }
            .sortedBy { it.lessonNumber }

        return AttendanceDayDetail(
            studentId = studentId,
            date = date,
            lessons = lessons,
        )
    }

    private fun loadStudents(classId: Long): List<AttendanceStudentRow> =
        database.schoolDatabaseQueries.selectStudentsByClass(classId) {
                studentId, userSurname, userName, patronymic,
            ->
            AttendanceStudentRow(
                id = studentId,
                fullName = listOf(userSurname, userName, patronymic).filterNotNull().joinToString(" "),
            )
        }.executeAsList()

    private fun formatTimeRange(start: String?, end: String?, lessonNumber: Int): String {
        if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
            return "${start.take(5)} – ${end.take(5)}"
        }
        return defaultLessonTimes[lessonNumber] ?: "$lessonNumber пара"
    }

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        else -> 30
    }

    private fun isoDate(year: Int, month: Int, day: Int): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    companion object {
        private val defaultLessonTimes = mapOf(
            1 to "08:30 – 09:15",
            2 to "09:25 – 10:10",
            3 to "10:20 – 11:05",
        )
    }
}
