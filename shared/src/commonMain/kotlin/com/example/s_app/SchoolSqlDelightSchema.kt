package com.example.s_app

object SchoolSqlDelightSchema {
    val statements: List<String> = listOf(
        """
        CREATE TABLE roles (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE users (
            id TEXT NOT NULL PRIMARY KEY,
            full_name TEXT NOT NULL,
            role_id TEXT NOT NULL REFERENCES roles(id),
            linked_person_id TEXT
        );
        """.trimIndent(),
        """
        CREATE TABLE academic_years (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL,
            starts_at TEXT NOT NULL,
            ends_at TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE periods (
            id TEXT NOT NULL PRIMARY KEY,
            academic_year_id TEXT NOT NULL REFERENCES academic_years(id),
            title TEXT NOT NULL,
            starts_at TEXT NOT NULL,
            ends_at TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE school_classes (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL,
            academic_year_id TEXT NOT NULL REFERENCES academic_years(id)
        );
        """.trimIndent(),
        """
        CREATE TABLE students (
            id TEXT NOT NULL PRIMARY KEY,
            full_name TEXT NOT NULL,
            class_id TEXT NOT NULL REFERENCES school_classes(id)
        );
        """.trimIndent(),
        """
        CREATE TABLE teachers (
            id TEXT NOT NULL PRIMARY KEY,
            full_name TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE enrollments (
            id TEXT NOT NULL PRIMARY KEY,
            student_id TEXT NOT NULL REFERENCES students(id),
            class_id TEXT NOT NULL REFERENCES school_classes(id),
            enrolled_at TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE subjects (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE curriculums (
            id TEXT NOT NULL PRIMARY KEY,
            class_id TEXT NOT NULL REFERENCES school_classes(id),
            subject_id TEXT NOT NULL REFERENCES subjects(id),
            weekly_hours INTEGER NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE study_subgroups (
            id TEXT NOT NULL PRIMARY KEY,
            class_id TEXT NOT NULL REFERENCES school_classes(id),
            title TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE subject_subgroups (
            id TEXT NOT NULL PRIMARY KEY,
            subject_id TEXT NOT NULL REFERENCES subjects(id),
            subgroup_id TEXT NOT NULL REFERENCES study_subgroups(id)
        );
        """.trimIndent(),
        """
        CREATE TABLE bell_schedules (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE lesson_times (
            id TEXT NOT NULL PRIMARY KEY,
            bell_schedule_id TEXT NOT NULL REFERENCES bell_schedules(id),
            lesson_number INTEGER NOT NULL,
            starts_at TEXT NOT NULL,
            ends_at TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE rooms (
            id TEXT NOT NULL PRIMARY KEY,
            title TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE teacher_loads (
            id TEXT NOT NULL PRIMARY KEY,
            teacher_id TEXT NOT NULL REFERENCES teachers(id),
            class_id TEXT NOT NULL REFERENCES school_classes(id),
            subject_id TEXT NOT NULL REFERENCES subjects(id),
            period_id TEXT NOT NULL REFERENCES periods(id),
            weekly_hours INTEGER NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE schedule_versions (
            id TEXT NOT NULL PRIMARY KEY,
            academic_year_id TEXT NOT NULL REFERENCES academic_years(id),
            title TEXT NOT NULL,
            active_from TEXT NOT NULL,
            is_active INTEGER AS Boolean NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE schedule_slots (
            id TEXT NOT NULL PRIMARY KEY,
            weekday INTEGER NOT NULL,
            lesson_number INTEGER NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE schedule_cells (
            id TEXT NOT NULL PRIMARY KEY,
            version_id TEXT NOT NULL REFERENCES schedule_versions(id),
            slot_id TEXT NOT NULL REFERENCES schedule_slots(id),
            class_id TEXT NOT NULL REFERENCES school_classes(id),
            subject_id TEXT NOT NULL REFERENCES subjects(id),
            teacher_id TEXT NOT NULL REFERENCES teachers(id),
            room_id TEXT NOT NULL REFERENCES rooms(id),
            subgroup_id TEXT REFERENCES study_subgroups(id),
            lesson_type TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE lessons_on_date (
            id TEXT NOT NULL PRIMARY KEY,
            schedule_cell_id TEXT NOT NULL REFERENCES schedule_cells(id),
            date TEXT NOT NULL,
            topic TEXT NOT NULL,
            homework TEXT NOT NULL,
            sync_state TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE schedule_replacements (
            id TEXT NOT NULL PRIMARY KEY,
            lesson_on_date_id TEXT NOT NULL REFERENCES lessons_on_date(id),
            replacement_teacher_id TEXT REFERENCES teachers(id),
            replacement_room_id TEXT REFERENCES rooms(id),
            note TEXT NOT NULL,
            sync_state TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE grade_records (
            id TEXT NOT NULL PRIMARY KEY,
            lesson_on_date_id TEXT NOT NULL REFERENCES lessons_on_date(id),
            student_id TEXT NOT NULL REFERENCES students(id),
            value INTEGER NOT NULL,
            comment TEXT NOT NULL,
            sync_state TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE attendance_records (
            id TEXT NOT NULL PRIMARY KEY,
            lesson_on_date_id TEXT NOT NULL REFERENCES lessons_on_date(id),
            student_id TEXT NOT NULL REFERENCES students(id),
            status TEXT NOT NULL,
            sync_state TEXT NOT NULL
        );
        """.trimIndent(),
        """
        CREATE TABLE sync_operations (
            id TEXT NOT NULL PRIMARY KEY,
            entity_name TEXT NOT NULL,
            entity_id TEXT NOT NULL,
            operation TEXT NOT NULL,
            state TEXT NOT NULL
        );
        """.trimIndent(),
    )
}
