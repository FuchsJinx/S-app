package com.example.s_app.database

/** Таблицы, которые синхронизируются только построчно (оценки, замены). */
val SCHOOL_INCREMENTAL_SYNC_TABLES: Set<String> = setOf(
    "lesson_instances",
    "schedule_replacements",
)

/** Порядок удаления: сначала зависимые таблицы. */
val SCHOOL_TABLE_WIPE_ORDER: List<String> = listOf(
    "lesson_instances",
    "schedule_replacements",
    "timetable_cells",
    "timetable_slots",
    "schedule_versions",
    "bell_periods",
    "bell_schedules",
    "student_subgroup_memberships",
    "student_enrollments",
    "teacher_assignments",
    "class_subjects",
    "students",
    "study_groups",
    "classes",
    "periods",
    "academic_years",
    "teachers",
    "users",
    "rooms",
    "subjects",
    "lesson_types",
    "roles",
)

/** Справочники и расписание — полными снимками; журнал в снимки не входит. */
val SCHOOL_SNAPSHOT_TABLES: List<String> = SCHOOL_TABLE_WIPE_ORDER.filter {
    it !in SCHOOL_INCREMENTAL_SYNC_TABLES
}

/** Порядок вставки: сначала родительские таблицы (users → students → student_enrollments). */
val SCHOOL_TABLE_INSERT_ORDER: List<String> = SCHOOL_TABLE_WIPE_ORDER.asReversed()
