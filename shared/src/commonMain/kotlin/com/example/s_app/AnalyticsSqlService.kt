package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

class AnalyticsSqlService(
    private val database: SqlSchoolDatabase,
) {
    fun classPerformance(): List<ClassPerformanceReport> =
        database.schoolDatabaseQueries.selectClassPerformance().executeAsList().map { row ->
            ClassPerformanceReport(
                classTitle = "${row.parallel}${row.class_letter}",
                averageGrade = row.average_grade ?: 0.0,
                gradeCount = row.grade_count.toInt(),
                absenceCount = (row.absence_count ?: 0L).toInt(),
            )
        }

    fun teacherLoads(): List<TeacherLoadReport> =
        database.schoolDatabaseQueries.selectTeacherLoadRows().executeAsList()
            .groupBy { it.teacher_id }
            .map { (_, rows) ->
                val first = rows.first()
                val fullName = listOf(first.user_surname, first.user_name, first.patronymic_user)
                    .filterNotNull()
                    .joinToString(" ")
                TeacherLoadReport(
                    teacherName = fullName,
                    weeklyHours = rows.map { it.timetable_cell_id }.distinct().size,
                    subjects = rows.map { it.subject_name }.distinct(),
                )
            }
            .sortedBy { it.teacherName }

    fun studentPerformance(): List<StudentPerformanceReport> =
        database.schoolDatabaseQueries.selectStudentPerformanceRows().executeAsList().map { row ->
            StudentPerformanceReport(
                studentId = row.student_id,
                studentName = listOf(row.user_surname, row.user_name, row.patronymic_user)
                    .filterNotNull()
                    .joinToString(" "),
                classTitle = if (row.parallel != null && row.class_letter != null) {
                    "${row.parallel}${row.class_letter}"
                } else {
                    "—"
                },
                averageGrade = row.average_grade ?: 0.0,
                gradeCount = row.grade_count?.toInt() ?: 0,
                absenceCount = row.absence_count?.toInt() ?: 0,
                qualityGradeCount = row.quality_grade_count?.toInt() ?: 0,
            )
        }
}
