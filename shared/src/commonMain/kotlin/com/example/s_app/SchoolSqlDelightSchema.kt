package com.example.s_app

object SchoolSqlDelightSchema {
    const val databaseName: String = "SchoolDatabase"
    const val packageName: String = "com.example.s_app.database"
    const val schemaPath: String = "shared/src/commonMain/sqldelight/com/example/s_app/database/SchoolDatabase.sq"

    val tableNames: List<String> = listOf(
        "roles",
        "users",
        "teachers",
        "rooms",
        "academic_years",
        "periods",
        "classes",
        "study_groups",
        "subjects",
        "class_subjects",
        "teacher_assignments",
        "students",
        "student_enrollments",
        "student_subgroup_memberships",
        "bell_schedules",
        "bell_periods",
        "schedule_versions",
        "timetable_slots",
        "timetable_cells",
        "schedule_replacements",
        "lesson_types",
        "lesson_instances",
        "sync_metadata",
    )
}
