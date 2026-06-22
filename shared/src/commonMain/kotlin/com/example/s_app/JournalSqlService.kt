package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

data class JournalStudent(
    val id: Long,
    val fullName: String,
)

data class JournalEntry(
    val id: Long,
    val lessonDate: String,
    val studentId: Long,
    val gradeValue: Long?,
    val attendanceValue: Boolean,
    val gradeComment: String?,
    val homework: String?,
)

data class JournalViewData(
    val classLabel: String,
    val subjectLabel: String,
    val students: List<JournalStudent>,
    val dates: List<String>,
    val entries: Map<Pair<Long, String>, JournalEntry>,
    val timetableCellId: Long?,
    /** Дни недели (1=пн … 7=вс), когда есть урок по выбранному классу и предмету */
    val scheduledWeekdays: Set<Int>,
)

enum class AbsenceReasonType { Illness, Family, Unexcused }

enum class AbsenceStatus { Confirmed, Pending }

data class AbsenceRow(
    val id: Long,
    val studentId: Long,
    val lessonDate: String,
    val studentName: String,
    val dateLabel: String,
    val lessonsCount: Int,
    val reason: String,
    val reasonType: AbsenceReasonType,
    val status: AbsenceStatus,
)

data class HomeworkAssignmentRow(
    val id: Long,
    val subjectId: Long,
    val subjectName: String,
    val classLabel: String,
    val lessonDate: String,
    val dueDateHomework: String?,
    val dueDateLabel: String,
    val description: String,
    val completedCount: Int,
    val totalCount: Int,
)

data class StudentHomeworkRow(
    val subjectId: Long,
    val subjectName: String,
    val classLabel: String,
    val lessonDate: String,
    val lessonDateLabel: String,
    val dueDateHomework: String?,
    val dueDateLabel: String,
    val description: String,
    val isCompleted: Boolean,
    val lessonInstanceId: Long?,
)

data class StudentDiaryLessonSlot(
    val lessonNumber: Int,
    val subjectName: String,
    val homework: String,
    val gradeDisplay: String,
    val teacherInitials: String,
    val gradeValue: Int? = null,
    val gradeComment: String? = null,
    val isAbsent: Boolean = false,
    val dueDateHomework: String? = null,
    val isHomeworkCompleted: Boolean = false,
)

data class StudentDiaryDay(
    val weekday: Int,
    val weekdayLabel: String,
    val date: String,
    val dateLabel: String,
    val lessons: List<StudentDiaryLessonSlot>,
)

data class StudentDiaryWeek(
    val monthLabel: String,
    val days: List<StudentDiaryDay>,
)

data class JournalClassOption(
    val id: Long,
    val label: String,
)

data class JournalSubjectOption(
    val id: Long,
    val name: String,
)

data class JournalFilter(
    val startDate: String,
    val endDate: String,
    val classId: Long,
    val subjectId: Long,
    val studentQuery: String = "",
    val minGrade: Int? = null,
    val maxGrade: Int? = null,
)

data class JournalContext(
    val academicYearLabel: String,
    val periodLabel: String?,
    val classId: Long,
    val subjectId: Long,
    val defaultStartDate: String,
    val defaultEndDate: String,
)

class JournalSqlService(
    private val database: SqlSchoolDatabase,
) {
    companion object {
        const val HOMEWORK_COMPLETED_MARKER = "✓ ДЗ выполнено"

        fun isHomeworkCompleted(gradeComment: String?): Boolean =
            gradeComment == HOMEWORK_COMPLETED_MARKER
    }
    fun loadJournalContext(): JournalContext {
        val queries = database.schoolDatabaseQueries
        val academicYear = queries.selectCurrentAcademicYear().executeAsOneOrNull()
        val classSubject = queries.selectDefaultJournalClassSubject().executeAsOneOrNull()
        val classId = classSubject?.class_id ?: 1L
        val subjectId = classSubject?.subject_id ?: 1L
        val bounds = queries.selectLessonDateBoundsForClassSubject(classId, subjectId).executeAsOneOrNull()
        val startDate = bounds?.start_date ?: academicYear?.start_date ?: "2026-06-08"
        val endDate = bounds?.end_date ?: academicYear?.end_date ?: "2026-06-17"
        val periodLabel = queries.selectPeriodLabelForDate(startDate, startDate).executeAsOneOrNull()
        return JournalContext(
            academicYearLabel = academicYear?.year_name ?: "—",
            periodLabel = periodLabel,
            classId = classId,
            subjectId = subjectId,
            defaultStartDate = startDate,
            defaultEndDate = endDate,
        )
    }

    fun loadJournal(
        classId: Long = 1L,
        subjectId: Long = 1L,
        startDate: String = "2026-06-08",
        endDate: String = "2026-06-17",
    ): JournalViewData {
        val classRow = database.schoolDatabaseQueries.selectClassById(classId).executeAsOneOrNull()
        val subjectRow = database.schoolDatabaseQueries.selectSubjectById(subjectId).executeAsOneOrNull()
        val timetableCellId = database.schoolDatabaseQueries.selectTimetableCellByClassAndSubject(classId, subjectId).executeAsOneOrNull()

        val students = database.schoolDatabaseQueries.selectStudentsByClass(classId) {
                studentId: Long,
                userSurname: String,
                userName: String,
                patronymic: String?,
            ->
            JournalStudent(
                id = studentId,
                fullName = listOf(userSurname, userName, patronymic).filterNotNull().joinToString(" "),
            )
        }.executeAsList()

        val entriesList = database.schoolDatabaseQueries.selectLessonInstancesByClassAndSubject(
            classId,
            subjectId,
            startDate,
            endDate,
        ) { id, _, _, lessonDate, _, studentId, gradeValue, attendanceValue, gradeComment, homework, _, _ ->
                JournalEntry(
                    id = id,
                    lessonDate = lessonDate,
                    studentId = studentId,
                    gradeValue = gradeValue,
                    attendanceValue = attendanceValue,
                    gradeComment = gradeComment,
                    homework = homework,
                )
        }.executeAsList()

        val dates = buildDateRange(startDate, endDate)
        val scheduledWeekdays = loadScheduledWeekdays(classId, subjectId)
        val entriesMap = entriesList
            .groupBy { it.studentId to it.lessonDate }
            .mapValues { (_, items) ->
                items.firstOrNull { !it.attendanceValue }
                    ?: items.firstOrNull { it.attendanceValue && it.gradeValue != null }
                    ?: items.firstOrNull { it.attendanceValue }
                    ?: items.first()
            }

        val classLabel = classRow?.let { "${it.parallel}${it.class_letter}" } ?: "—"
        val subjectLabel = subjectRow?.subject_name ?: "—"

        return JournalViewData(
            classLabel = classLabel,
            subjectLabel = subjectLabel,
            students = students,
            dates = dates,
            entries = entriesMap,
            timetableCellId = timetableCellId,
            scheduledWeekdays = scheduledWeekdays,
        )
    }

    fun loadScheduledWeekdays(classId: Long, subjectId: Long): Set<Int> =
        database.schoolDatabaseQueries
            .selectClassSubjectWeekdays(classId, subjectId)
            .executeAsList()
            .map { it.toInt() }
            .toSet()

    fun loadStudentClassId(studentId: Long): Long? =
        database.schoolDatabaseQueries.selectStudentClassId(studentId).executeAsOneOrNull()

    fun loadClassOptions(): List<JournalClassOption> =
        database.schoolDatabaseQueries.selectAllClasses().executeAsList().map {
            JournalClassOption(id = it.class_id, label = "${it.parallel}${it.class_letter}")
        }

    fun loadSubjectOptions(classId: Long): List<JournalSubjectOption> =
        database.schoolDatabaseQueries.selectClassSubjects(classId).executeAsList().map {
            JournalSubjectOption(id = it.subject_id, name = it.subject_name)
        }

    fun validateGrade(grade: String): String? = when {
        grade.isBlank() -> null
        grade.toIntOrNull() == null -> "Оценка должна быть числом"
        grade.toInt() !in 2..5 -> "Оценка должна быть от 2 до 5"
        else -> null
    }

    fun validateLessonDate(classId: Long, subjectId: Long, date: String): String? = when {
        isFutureDate(date) -> "Нельзя выставлять оценки и «Н» за будущие даты"
        resolveTimetableCellId(classId, subjectId, date) == null ->
            "В этот день нет урока по расписанию (учтите числитель/знаменатель)"
        else -> null
    }

    fun updateAbsenceReason(studentId: Long, lessonDate: String, reason: String) {
        val normalized = reason.trim()
        require(normalized.isNotBlank()) { "Укажите причину пропуска" }
        database.schoolDatabaseQueries.updateAbsenceReasonByStudentAndDate(
            grade_comment = normalized,
            student_id = studentId,
            lesson_date = lessonDate,
        )
    }

    fun updateHomeworkAssignment(
        classId: Long,
        subjectId: Long,
        lessonDate: String,
        oldDescription: String,
        newDescription: String,
        newDueDate: String?,
    ) {
        val description = newDescription.trim()
        require(description.isNotBlank()) { "Укажите описание задания" }
        val ids = database.schoolDatabaseQueries
            .selectHomeworkInstanceIdsByKey(classId, subjectId, oldDescription, lessonDate)
            .executeAsList()
        ids.forEach { lessonInstanceId ->
            database.schoolDatabaseQueries.updateHomeworkDescriptionById(
                description_homework = description,
                due_date_homework = newDueDate,
                lesson_instance_id = lessonInstanceId,
            )
        }
    }

    fun createHomeworkAssignment(
        classId: Long,
        subjectId: Long,
        lessonDate: String,
        description: String,
        dueDate: String?,
    ) {
        val normalized = description.trim()
        require(normalized.isNotBlank()) { "Укажите описание задания" }
        val cellId = resolveTimetableCellId(classId, subjectId, lessonDate)
            ?: error("Не найден урок для выбранного класса и предмета (учтите числитель/знаменатель)")
        val students = database.schoolDatabaseQueries.selectStudentsByClass(classId).executeAsList()
        students.forEach { student ->
            val existingId = database.schoolDatabaseQueries
                .selectLessonInstanceByCellDateAndStudent(cellId, lessonDate, student.student_id)
                .executeAsOneOrNull()
            if (existingId == null) {
                database.schoolDatabaseQueries.insertLessonInstanceCrud(
                    timetable_cell_id = cellId,
                    lesson_type_id = 1L,
                    lesson_date = lessonDate,
                    lesson_topic = "Домашнее задание",
                    student_id = student.student_id,
                    grade_value = null,
                    attendance_value = true,
                    grade_comment = null,
                    description_homework = normalized,
                    due_date_homework = dueDate,
                    sync_status = "pending",
                )
            } else {
                database.schoolDatabaseQueries.updateLessonInstanceCrud(
                    grade_value = null,
                    attendance_value = true,
                    grade_comment = null,
                    description_homework = normalized,
                    due_date_homework = dueDate,
                    sync_status = "pending",
                    lesson_instance_id = existingId,
                )
            }
        }
    }

    fun deleteHomeworkAssignment(
        classId: Long,
        subjectId: Long,
        lessonDate: String,
        description: String,
    ) {
        val ids = database.schoolDatabaseQueries
            .selectHomeworkInstanceIdsByKey(classId, subjectId, description, lessonDate)
            .executeAsList()
        ids.forEach { lessonInstanceId ->
            database.schoolDatabaseQueries.deleteLessonInstanceCrud(lessonInstanceId)
        }
    }

    fun markJournalAbsence(
        classId: Long,
        subjectId: Long,
        studentId: Long,
        date: String,
        comment: String? = null,
    ) {
        validateLessonDate(classId, subjectId, date)?.let { require(false) { it } }
        val timetableCellId = resolveTimetableCellId(classId, subjectId, date)
            ?: error("Не найден урок в расписании на этот день")
        upsertLessonInstance(
            classId = classId,
            subjectId = subjectId,
            timetableCellId = timetableCellId,
            studentId = studentId,
            date = date,
            grade = null,
            attendance = false,
            comment = comment,
            homework = null,
        )
    }

    fun upsertJournalEntry(
        classId: Long,
        subjectId: Long,
        studentId: Long,
        date: String,
        grade: Long?,
        attendance: Boolean,
        comment: String?,
        homework: String?,
    ) {
        if (grade != null || !attendance) {
            validateLessonDate(classId, subjectId, date)?.let { require(false) { it } }
        }
        val timetableCellId = resolveTimetableCellId(classId, subjectId, date)
            ?: error("Не найден урок в расписании на этот день")
        upsertLessonInstance(
            classId = classId,
            subjectId = subjectId,
            timetableCellId = timetableCellId,
            studentId = studentId,
            date = date,
            grade = grade,
            attendance = attendance,
            comment = comment,
            homework = homework,
        )
    }

    private fun resolveTimetableCellId(classId: Long, subjectId: Long, date: String): Long? {
        val weekday = isoWeekdayMonFirst(date).toLong()
        val periodStart = database.schoolDatabaseQueries
            .selectPeriodStartForDate(date, date)
            .executeAsOneOrNull()
        val parity = weekParityDbValueForDate(date, periodStart)
        return database.schoolDatabaseQueries
            .selectTimetableCellByClassSubjectWeekdayParity(classId, subjectId, weekday, parity)
            .executeAsOneOrNull()
    }

    private fun upsertLessonInstance(
        classId: Long,
        subjectId: Long,
        timetableCellId: Long,
        studentId: Long,
        date: String,
        grade: Long?,
        attendance: Boolean,
        comment: String?,
        homework: String?,
    ) {
        val queries = database.schoolDatabaseQueries
        val existingId = queries
            .selectLessonInstanceByCellDateAndStudent(timetableCellId, date, studentId)
            .executeAsOneOrNull()
            ?: queries.selectLessonInstanceByClassSubjectDateStudent(
                class_id = classId,
                subject_id = subjectId,
                lesson_date = date,
                student_id = studentId,
            ).executeAsOneOrNull()

        if (existingId == null) {
            queries.insertLessonInstanceCrud(
                timetable_cell_id = timetableCellId,
                lesson_type_id = 1L,
                lesson_date = date,
                lesson_topic = if (attendance) "Тема урока" else "Пропуск",
                student_id = studentId,
                grade_value = grade,
                attendance_value = attendance,
                grade_comment = comment,
                description_homework = homework,
                due_date_homework = null,
                sync_status = "pending",
            )
        } else {
            queries.relocateLessonInstanceCell(
                timetable_cell_id = timetableCellId,
                lesson_instance_id = existingId,
            )
            queries.updateLessonInstanceCrud(
                grade_value = grade,
                attendance_value = attendance,
                grade_comment = comment,
                description_homework = homework,
                due_date_homework = null,
                sync_status = "pending",
                lesson_instance_id = existingId,
            )
        }
    }

    fun deleteJournalEntry(entryId: Long) {
        database.schoolDatabaseQueries.deleteLessonInstanceCrud(entryId)
    }

    fun loadAbsences(
        classId: Long = 1L,
        subjectId: Long = 1L,
        startDate: String = "2026-06-08",
        endDate: String = "2026-06-17",
    ): List<AbsenceRow> {
        val students = database.schoolDatabaseQueries.selectStudentsByClass(classId).executeAsList()
        val studentNames = students.associate {
            it.student_id to listOf(it.user_surname, it.user_name, it.patronymic_user).filterNotNull().joinToString(" ")
        }

        return database.schoolDatabaseQueries.selectLessonInstancesByClassAndSubject(
            classId,
            subjectId,
            startDate,
            endDate,
        ).executeAsList()
            .filter { !it.attendance_value }
            .groupBy { it.student_id to it.lesson_date }
            .map { (key, items) ->
                val (studentId, lessonDate) = key
                val first = items.first()
                val reason = first.grade_comment ?: "Без уважительной причины"
                AbsenceRow(
                    id = first.lesson_instance_id,
                    studentId = studentId,
                    lessonDate = lessonDate,
                    studentName = studentNames[studentId] ?: "Ученик $studentId",
                    dateLabel = formatDateLabel(lessonDate),
                    lessonsCount = items.size.coerceAtLeast(1),
                    reason = reason,
                    reasonType = reasonTypeFromText(reason),
                    status = if (items.all { it.sync_status == "synced" }) AbsenceStatus.Confirmed else AbsenceStatus.Pending,
                )
            }
            .sortedWith(compareBy({ it.dateLabel }, { it.studentName }))
    }

    fun confirmAbsence(studentId: Long, lessonDate: String) {
        database.schoolDatabaseQueries.updateAbsenceStatusByStudentAndDate("synced", studentId, lessonDate)
    }

    fun rejectAbsence(studentId: Long, lessonDate: String) {
        database.schoolDatabaseQueries.deleteAbsencesByStudentAndDate(studentId, lessonDate)
    }

    fun loadHomework(
        classId: Long = 1L,
        startDate: String = "2026-06-08",
        endDate: String = "2026-06-17",
    ): List<HomeworkAssignmentRow> {
        val classRow = database.schoolDatabaseQueries.selectClassById(classId).executeAsOneOrNull()
        val classLabel = classRow?.let { "${it.parallel}${it.class_letter}" } ?: "—"
        val totalStudents = database.schoolDatabaseQueries.selectStudentsByClass(classId).executeAsList().size

        return database.schoolDatabaseQueries
            .selectHomeworkInstancesByClass(classId, startDate, endDate)
            .executeAsList()
            .groupBy { "${it.subject_id}|${it.lesson_date}|${it.description_homework}|${it.due_date_homework}" }
            .map { (_, items) ->
                val first = items.first()
                val completed = items.count { isHomeworkCompleted(it.grade_comment) }
                HomeworkAssignmentRow(
                    id = first.lesson_instance_id,
                    subjectId = first.subject_id,
                    subjectName = first.subject_name,
                    classLabel = classLabel,
                    lessonDate = first.lesson_date,
                    dueDateHomework = first.due_date_homework,
                    dueDateLabel = formatDateLabel(first.due_date_homework ?: first.lesson_date),
                    description = first.description_homework.orEmpty(),
                    completedCount = completed,
                    totalCount = totalStudents.coerceAtLeast(1),
                )
            }
            .sortedWith(compareBy({ it.dueDateLabel }, { it.subjectName }))
    }

    fun loadStudentDiaryWeek(
        studentId: Long,
        classId: Long,
        weekStartDate: String,
        maxLessonSlots: Int = 8,
    ): StudentDiaryWeek {
        val queries = database.schoolDatabaseQueries
        val monthLabel = monthTitleRu(weekStartDate.substring(5, 7).toIntOrNull() ?: 1)
        val days = (1..6).map { weekday ->
            val date = shiftIsoDate(weekStartDate, weekday - 1)
            val periodStart = queries.selectPeriodStartForDate(date, date).executeAsOneOrNull()
            val parity = weekParityDbValueForDate(date, periodStart)
            val rows = queries.selectStudentDiaryDayLessons(
                lesson_date = date,
                student_id = studentId,
                class_id = classId,
                weekday = weekday.toLong(),
            ).executeAsList()
                .filter { row ->
                    row.week_parity == WeekParityMode.Every.dbValue || row.week_parity == parity
                }
            val byLesson = rows.groupBy { it.lesson_number.toInt() }
                .mapValues { (_, items) -> items.first() }
            val lessons = (1..maxLessonSlots).map { lessonNumber ->
                val row = byLesson[lessonNumber]
                if (row == null) {
                    StudentDiaryLessonSlot(
                        lessonNumber = lessonNumber,
                        subjectName = "",
                        homework = "",
                        gradeDisplay = "",
                        teacherInitials = "",
                    )
                } else {
                    val homeworkCompleted = isHomeworkCompleted(row.grade_comment)
                    val gradeDisplay = when {
                        row.attendance_value == false -> "Н"
                        row.grade_value != null -> row.grade_value.toString()
                        else -> ""
                    }
                    val homework = row.description_homework.orEmpty()
                        .takeIf { it.isNotBlank() && !homeworkCompleted }
                        .orEmpty()
                    StudentDiaryLessonSlot(
                        lessonNumber = lessonNumber,
                        subjectName = row.subject_name,
                        homework = homework,
                        gradeDisplay = gradeDisplay,
                        teacherInitials = formatTeacherInitials(row.user_surname, row.user_name),
                        gradeValue = row.grade_value?.toInt(),
                        gradeComment = row.grade_comment?.takeUnless { homeworkCompleted },
                        isAbsent = row.attendance_value == false,
                        dueDateHomework = row.due_date_homework,
                        isHomeworkCompleted = homeworkCompleted,
                    )
                }
            }
            StudentDiaryDay(
                weekday = weekday,
                weekdayLabel = diaryWeekdayLabel(weekday),
                date = date,
                dateLabel = formatDateLabel(date),
                lessons = lessons,
            )
        }
        return StudentDiaryWeek(monthLabel = monthLabel, days = days)
    }

    fun loadStudentHomework(
        studentId: Long,
        classId: Long,
        startDate: String,
        endDate: String,
    ): List<StudentHomeworkRow> {
        val classRow = database.schoolDatabaseQueries.selectClassById(classId).executeAsOneOrNull()
        val classLabel = classRow?.let { "${it.parallel}${it.class_letter}" } ?: "—"

        return database.schoolDatabaseQueries
            .selectHomeworkInstancesByClass(classId, startDate, endDate)
            .executeAsList()
            .groupBy { "${it.subject_id}|${it.lesson_date}|${it.description_homework}|${it.due_date_homework}" }
            .map { (_, items) ->
                val first = items.first()
                val studentInstance = items.find { it.student_id == studentId }
                StudentHomeworkRow(
                    subjectId = first.subject_id,
                    subjectName = first.subject_name,
                    classLabel = classLabel,
                    lessonDate = first.lesson_date,
                    lessonDateLabel = formatDateLabel(first.lesson_date),
                    dueDateHomework = first.due_date_homework,
                    dueDateLabel = formatDateLabel(first.due_date_homework ?: first.lesson_date),
                    description = first.description_homework.orEmpty(),
                    isCompleted = isHomeworkCompleted(studentInstance?.grade_comment),
                    lessonInstanceId = studentInstance?.lesson_instance_id,
                )
            }
            .sortedWith(compareBy({ it.dueDateLabel }, { it.subjectName }))
    }

    fun setStudentHomeworkCompleted(
        studentId: Long,
        classId: Long,
        subjectId: Long,
        lessonDate: String,
        description: String,
        completed: Boolean,
    ) {
        val instanceId = database.schoolDatabaseQueries
            .selectHomeworkInstanceForStudent(
                class_id = classId,
                subject_id = subjectId,
                lesson_date = lessonDate,
                description_homework = description,
                student_id = studentId,
            )
            .executeAsOneOrNull()
            ?: error("Не найдено домашнее задание")
        database.schoolDatabaseQueries.updateHomeworkCompletionById(
            grade_comment = if (completed) HOMEWORK_COMPLETED_MARKER else null,
            lesson_instance_id = instanceId,
        )
    }

    private fun buildDateRange(startDate: String, endDate: String): List<String> {
        val result = mutableListOf<String>()
        var current = startDate
        while (current <= endDate) {
            result += current
            current = shiftIsoDate(current, 1)
        }
        return result
    }

    private fun shiftIsoDate(isoDate: String, days: Int): String {
        val parts = isoDate.split("-").map { it.toInt() }
        var y = parts[0]
        var m = parts[1]
        var d = parts[2] + days
        val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        while (d > monthDays[m - 1]) {
            d -= monthDays[m - 1]
            m += 1
            if (m > 12) { m = 1; y += 1 }
        }
        while (d < 1) {
            m -= 1
            if (m < 1) { m = 12; y -= 1 }
            d += monthDays[m - 1]
        }
        return isoDate(y, m, d)
    }

    private fun formatTeacherInitials(surname: String, name: String): String {
        val initial = name.firstOrNull()?.let { "$it." }.orEmpty()
        return listOf(surname, initial).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun diaryWeekdayLabel(weekday: Int): String = when (weekday) {
        1 -> "ПОНЕДЕЛЬНИК"
        2 -> "ВТОРНИК"
        3 -> "СРЕДА"
        4 -> "ЧЕТВЕРГ"
        5 -> "ПЯТНИЦА"
        6 -> "СУББОТА"
        else -> "ДЕНЬ $weekday"
    }

    private fun formatDateLabel(isoDate: String): String {
        val parts = isoDate.split("-")
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }

    private fun isoDate(year: Int, month: Int, day: Int): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    private fun reasonTypeFromText(reason: String): AbsenceReasonType = when {
        reason.contains("Болез", ignoreCase = true) -> AbsenceReasonType.Illness
        reason.contains("Семей", ignoreCase = true) -> AbsenceReasonType.Family
        else -> AbsenceReasonType.Unexcused
    }
}
