package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase
import com.example.s_app.database.SelectScheduleGridAll

data class ScheduleLessonCell(
    val cellId: Long,
    val subjectName: String,
    val teacherName: String,
    val teacherSurname: String,
    val roomNumber: String,
    val weekParity: WeekParityMode,
    val denominatorStyle: Boolean = false,
)

data class ScheduleSplitCell(
    val everyWeek: ScheduleLessonCell? = null,
    val numerator: ScheduleLessonCell? = null,
    val denominator: ScheduleLessonCell? = null,
)

data class ScheduleGridRow(
    val weekday: Int,
    val lessonNumber: Int,
    val timeLabel: String,
    val cellsByGroup: Map<String, ScheduleSplitCell>,
)

data class ScheduleGridData(
    val groupColumns: List<String>,
    val groupIds: Map<String, Long>,
    val rowsByDay: Map<Int, List<ScheduleGridRow>>,
    val activeWeekParityLabel: String,
    val highlightParity: WeekParityMode? = null,
)

data class WeeklyScheduleTimeRow(
    val lessonNumber: Int,
    val timeLabel: String,
)

data class WeeklyScheduleData(
    val studentLabel: String,
    val classLabel: String,
    val weekdays: List<Int> = (1..6).toList(),
    val timeRows: List<WeeklyScheduleTimeRow>,
    val cells: Map<Pair<Int, Int>, ScheduleSplitCell>,
    val activeWeekParityLabel: String = "Все недели",
    val highlightParity: WeekParityMode? = null,
)

data class ReplacementRow(
    val groupName: String,
    val lessonLabel: String,
    val insteadOf: String,
    val replacement: String,
    val room: String,
)

data class ScheduleContext(
    val academicYearLabel: String,
    val periodLabel: String?,
)

enum class ScheduleWeekFilter(val label: String) {
    Current("Текущая неделя"),
    Numerator("Числитель"),
    Denominator("Знаменатель"),
    All("Все недели"),
}

class ScheduleSqlService(
    private val database: SqlSchoolDatabase,
) {
    fun loadScheduleContext(): ScheduleContext {
        val queries = database.schoolDatabaseQueries
        val academicYear = queries.selectCurrentAcademicYear().executeAsOneOrNull()
        val referenceDate = queries.selectDistinctReplacementDates().executeAsList().firstOrNull()
            ?: academicYear?.start_date
        val periodLabel = referenceDate?.let { queries.selectPeriodLabelForDate(it, it).executeAsOneOrNull() }
        return ScheduleContext(
            academicYearLabel = academicYear?.year_name ?: "—",
            periodLabel = periodLabel,
        )
    }

    fun loadScheduleGrid(
        referenceDate: String = todayIsoDate(),
        weekFilter: ScheduleWeekFilter = ScheduleWeekFilter.Current,
    ): ScheduleGridData {
        val periodStart = database.schoolDatabaseQueries
            .selectPeriodStartForDate(referenceDate, referenceDate)
            .executeAsOneOrNull()
        val activeParityDb = when (weekFilter) {
            ScheduleWeekFilter.Current -> weekParityDbValueForDate(referenceDate, periodStart)
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator.dbValue
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator.dbValue
            ScheduleWeekFilter.All -> null
        }
        val activeLabel = when (weekFilter) {
            ScheduleWeekFilter.Current -> WeekParityMode.fromDbValue(activeParityDb).label
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator.label
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator.label
            ScheduleWeekFilter.All -> "Все недели"
        }
        val highlightParity = when (weekFilter) {
            ScheduleWeekFilter.Current -> WeekParityMode.fromDbValue(activeParityDb)
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator
            ScheduleWeekFilter.All -> null
        }
        val entries = database.schoolDatabaseQueries.selectScheduleGridAll().executeAsList().map { it.toSourceRow() }
        val bellTimes = loadBellTimeLabels()
        return buildScheduleGrid(
            entries = entries,
            activeLabel = activeLabel,
            highlightParity = highlightParity,
            includeEmptySlots = false,
            bellTimes = bellTimes,
        )
    }

    fun loadReplacements(date: String): List<ReplacementRow> =
        database.schoolDatabaseQueries.selectReplacementDetailsByDate(date).executeAsList().map { row ->
            val insteadOf = "${row.original_subject} (${row.original_teacher_surname})"
            val replacement = when {
                row.replacement_kind == "cancel" -> "нет"
                row.replacement_subject != null && row.replacement_teacher_surname != null ->
                    "${row.replacement_subject} (${row.replacement_teacher_surname})"
                row.replacement_teacher_surname != null ->
                    "(${row.replacement_teacher_surname})"
                else -> "нет"
            }
            ReplacementRow(
                groupName = row.group_name,
                lessonLabel = "${row.lesson_number} пара",
                insteadOf = insteadOf,
                replacement = replacement,
                room = row.replacement_room.orEmpty().ifBlank { "—" },
            )
        }

    fun loadReplacementsForStudent(studentId: Long, date: String): List<ReplacementRow> {
        if (date.isBlank()) return emptyList()
        val groupNames = loadStudentGroupNames(studentId)
        if (groupNames.isEmpty()) return emptyList()
        return loadReplacements(date).filter { it.groupName in groupNames }
    }

    fun loadStudentGroupNames(studentId: Long, referenceDate: String = todayIsoDate()): Set<String> {
        val groupIds = database.schoolDatabaseQueries
            .selectStudyGroupIdsForStudent(studentId, referenceDate, referenceDate)
            .executeAsList()
            .toSet()
        if (groupIds.isEmpty()) return emptySet()
        return database.schoolDatabaseQueries.selectStudyGroupOptions().executeAsList()
            .filter { it.study_group_id in groupIds }
            .map { it.group_name }
            .toSet()
    }

    fun loadReplacementDates(): List<String> =
        database.schoolDatabaseQueries.selectDistinctReplacementDates().executeAsList()

    fun loadWeeklyScheduleForStudent(
        studentId: Long,
        weekFilter: ScheduleWeekFilter = ScheduleWeekFilter.All,
        referenceDate: String = todayIsoDate(),
    ): WeeklyScheduleData {
        val queries = database.schoolDatabaseQueries
        val brief = queries.selectStudentBrief(studentId).executeAsOneOrNull()
        val studentLabel = brief?.let {
            formatPersonName(it.user_surname, it.user_name, it.patronymic_user)
        } ?: "Ученик $studentId"
        val classLabel = brief?.let { "${it.parallel}${it.class_letter}" } ?: "—"
        val groupIds = queries.selectStudyGroupIdsForStudent(studentId, referenceDate, referenceDate)
            .executeAsList()
            .toSet()
        val periodStart = queries.selectPeriodStartForDate(referenceDate, referenceDate).executeAsOneOrNull()
        val activeParityDb = when (weekFilter) {
            ScheduleWeekFilter.Current -> weekParityDbValueForDate(referenceDate, periodStart)
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator.dbValue
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator.dbValue
            ScheduleWeekFilter.All -> null
        }
        val activeLabel = when (weekFilter) {
            ScheduleWeekFilter.Current -> WeekParityMode.fromDbValue(activeParityDb).label
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator.label
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator.label
            ScheduleWeekFilter.All -> "Все недели"
        }
        val highlightParity = when (weekFilter) {
            ScheduleWeekFilter.Current -> WeekParityMode.fromDbValue(activeParityDb)
            ScheduleWeekFilter.Numerator -> WeekParityMode.Numerator
            ScheduleWeekFilter.Denominator -> WeekParityMode.Denominator
            ScheduleWeekFilter.All -> null
        }
        val entries = queries.selectScheduleGridAll().executeAsList()
            .filter { it.study_group_id in groupIds }
            .map { it.toSourceRow() }
        return buildWeeklySchedule(
            entries = entries,
            studentLabel = studentLabel,
            classLabel = classLabel,
            activeLabel = activeLabel,
            highlightParity = highlightParity,
            bellTimes = loadBellTimeLabels(),
        )
    }

    private fun loadBellTimeLabels(): Map<Int, String> {
        val scheduleId = database.schoolDatabaseQueries.selectDefaultBellScheduleId().executeAsOneOrNull()
            ?: database.schoolDatabaseQueries.selectAllBellSchedules().executeAsList().firstOrNull()?.bell_schedule_id
            ?: return emptyMap()
        return database.schoolDatabaseQueries.selectBellPeriods(scheduleId).executeAsList()
            .associate { row ->
                row.lesson_number.toInt() to formatTimeRangeLabel(row.start_time, row.end_time)
            }
            .filterValues { it.isNotBlank() }
    }

    private fun formatTimeRange(start: String?, end: String?, lessonNumber: Long): String {
        if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
            return "${start.take(5)} - ${end.take(5)}"
        }
        return defaultLessonTimes[lessonNumber.toInt()] ?: "—"
    }

    private fun formatPersonName(surname: String, name: String, patronymic: String?): String =
        listOf(surname, name, patronymic).filterNotNull().joinToString(" ")

    companion object {
        private val defaultLessonTimes = mapOf(
            0 to "08:00 - 08:30",
            1 to "08:30 - 09:15",
            2 to "09:25 - 10:10",
            3 to "10:25 - 11:10",
            4 to "11:20 - 12:05",
            5 to "12:15 - 13:00",
        )
    }
}

fun buildScheduleGrid(
    entries: List<ScheduleGridSourceRow>,
    activeLabel: String,
    columnGroups: List<Pair<String, Long>> = emptyList(),
    includeEmptySlots: Boolean = false,
    maxLessonNumber: Int = 6,
    slotLessonNumbers: List<Int>? = null,
    weekdays: IntRange = 1..6,
    highlightParity: WeekParityMode? = null,
    bellTimes: Map<Int, String> = emptyMap(),
): ScheduleGridData {
    val groupColumns = if (columnGroups.isNotEmpty()) {
        columnGroups.map { it.first }.distinct()
    } else {
        entries.map { it.groupName }.distinct().sorted()
    }
    val groupIds = columnGroups.toMap()
    val entriesBySlot = entries.groupBy { Triple(it.weekday.toInt(), it.lessonNumber.toInt(), it.groupName) }

    val lessonNumbers = slotLessonNumbers?.sorted()?.takeIf { it.isNotEmpty() }
        ?: if (includeEmptySlots && bellTimes.isNotEmpty()) bellTimes.keys.sorted()
        else null

    val slotKeys = when {
        includeEmptySlots && lessonNumbers != null ->
            weekdays.flatMap { weekday -> lessonNumbers.map { weekday to it } }
        includeEmptySlots ->
            weekdays.flatMap { weekday -> (1..maxLessonNumber).map { weekday to it } }
        else ->
            entries.map { it.weekday.toInt() to it.lessonNumber.toInt() }.distinct()
    }

    val rows = slotKeys
        .map { (weekday, lessonNumber) ->
            val timeLabel = entries
                .firstOrNull { it.weekday.toInt() == weekday && it.lessonNumber.toInt() == lessonNumber }
                ?.let { formatScheduleTimeLabel(it.startTime, it.endTime, it.lessonNumber) }
                ?: bellTimes[lessonNumber]
                ?: defaultScheduleTimeLabel(lessonNumber)
            val cells = groupColumns.associateWith { group ->
                val items = entriesBySlot[Triple(weekday, lessonNumber, group)].orEmpty()
                buildSplitCell(items)
            }
            ScheduleGridRow(
                weekday = weekday,
                lessonNumber = lessonNumber,
                timeLabel = timeLabel,
                cellsByGroup = cells,
            )
        }
        .sortedWith(compareBy({ it.weekday }, { it.lessonNumber }))

    return ScheduleGridData(
        groupColumns = groupColumns,
        groupIds = groupIds,
        rowsByDay = rows.groupBy { it.weekday },
        activeWeekParityLabel = activeLabel,
        highlightParity = highlightParity,
    )
}

fun buildWeeklySchedule(
    entries: List<ScheduleGridSourceRow>,
    studentLabel: String,
    classLabel: String,
    activeLabel: String = "Все недели",
    highlightParity: WeekParityMode? = null,
    weekdays: List<Int> = (1..6).toList(),
    bellTimes: Map<Int, String> = emptyMap(),
): WeeklyScheduleData {
    val lessonNumbers = when {
        bellTimes.isNotEmpty() -> bellTimes.keys.sorted()
        entries.isNotEmpty() -> entries.map { it.lessonNumber.toInt() }.distinct().sorted()
        else -> emptyList()
    }
    val timeRows = lessonNumbers.map { lessonNumber ->
        val timeLabel = entries
            .firstOrNull { it.lessonNumber.toInt() == lessonNumber }
            ?.let { formatScheduleTimeLabel(it.startTime, it.endTime, it.lessonNumber) }
            ?: bellTimes[lessonNumber]
            ?: defaultScheduleTimeLabel(lessonNumber)
        WeeklyScheduleTimeRow(lessonNumber, timeLabel)
    }
    val entriesBySlot = entries.groupBy { Pair(it.weekday.toInt(), it.lessonNumber.toInt()) }
    val cells = weekdays.flatMap { weekday ->
        lessonNumbers.map { lessonNumber ->
            Pair(weekday, lessonNumber) to buildSplitCell(entriesBySlot[Pair(weekday, lessonNumber)].orEmpty())
        }
    }.toMap()
    return WeeklyScheduleData(
        studentLabel = studentLabel,
        classLabel = classLabel,
        weekdays = weekdays,
        timeRows = timeRows,
        cells = cells,
        activeWeekParityLabel = activeLabel,
        highlightParity = highlightParity,
    )
}

fun buildScheduleGridFromEditorRows(
    rows: List<TimetableEditorRow>,
    columnGroups: List<Pair<String, Long>>,
    bellTimes: Map<Int, String> = emptyMap(),
): ScheduleGridData {
    val entries = rows.map { row ->
        ScheduleGridSourceRow(
            weekday = row.weekday.toLong(),
            lessonNumber = row.lessonNumber.toLong(),
            startTime = row.timeLabel.substringBefore(" - ").takeIf { row.timeLabel.contains("-") },
            endTime = row.timeLabel.substringAfter(" - ").takeIf { row.timeLabel.contains("-") },
            groupName = row.groupName,
            studyGroupId = row.studyGroupId,
            subjectName = row.subjectName,
            userSurname = row.teacherName.substringBefore(" "),
            userName = "",
            patronymicUser = null,
            roomNumber = row.roomLabel.substringAfter(",", row.roomLabel).trim(),
            timetableCellId = row.cellId,
            weekParity = row.weekParity.dbValue,
        )
    }
    val lessonNumbers = when {
        bellTimes.isNotEmpty() -> bellTimes.keys.sorted()
        rows.isNotEmpty() -> rows.map { it.lessonNumber }.distinct().sorted()
        else -> emptyList()
    }
    if (lessonNumbers.isEmpty()) {
        return buildScheduleGrid(
            entries = entries,
            activeLabel = "Составление",
            columnGroups = columnGroups,
            includeEmptySlots = false,
            bellTimes = bellTimes,
        )
    }
    return buildScheduleGrid(
        entries = entries,
        activeLabel = "Составление",
        columnGroups = columnGroups,
        includeEmptySlots = true,
        slotLessonNumbers = lessonNumbers,
        bellTimes = bellTimes,
    )
}

private fun buildSplitCell(items: List<ScheduleGridSourceRow>): ScheduleSplitCell {
    val every = items.firstOrNull { it.weekParity == WeekParityMode.Every.dbValue }?.toLessonCell()
    if (every != null) return ScheduleSplitCell(everyWeek = every)
    return ScheduleSplitCell(
        numerator = items.firstOrNull { it.weekParity == WeekParityMode.Numerator.dbValue }?.toLessonCell(),
        denominator = items.firstOrNull { it.weekParity == WeekParityMode.Denominator.dbValue }
            ?.toLessonCell(denominatorStyle = true),
    )
}

private fun ScheduleGridSourceRow.toLessonCell(denominatorStyle: Boolean = false): ScheduleLessonCell =
    ScheduleLessonCell(
        cellId = timetableCellId,
        subjectName = subjectName,
        teacherName = formatSchedulePersonName(userSurname, userName, patronymicUser),
        teacherSurname = userSurname,
        roomNumber = roomNumber,
        weekParity = WeekParityMode.fromDbValue(weekParity),
        denominatorStyle = denominatorStyle,
    )

private fun formatScheduleTimeLabel(start: String?, end: String?, lessonNumber: Long): String {
    if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
        return "${start.take(5)} - ${end.take(5)}"
    }
    return defaultScheduleTimeLabel(lessonNumber.toInt())
}

private fun defaultScheduleTimeLabel(lessonNumber: Int): String = when (lessonNumber) {
    1 -> "08:30 - 09:15"
    2 -> "09:25 - 10:10"
    3 -> "10:25 - 11:10"
    4 -> "11:20 - 12:05"
    5 -> "12:15 - 13:00"
    else -> "—"
}

private fun formatSchedulePersonName(surname: String, name: String, patronymic: String?): String =
    listOfNotNull(surname, name.takeIf { it.isNotBlank() }, patronymic?.takeIf { it.isNotBlank() }).joinToString(" ")

data class ScheduleGridSourceRow(
    val weekday: Long,
    val lessonNumber: Long,
    val startTime: String?,
    val endTime: String?,
    val groupName: String,
    val studyGroupId: Long = 0L,
    val subjectName: String,
    val userSurname: String,
    val userName: String,
    val patronymicUser: String?,
    val roomNumber: String,
    val timetableCellId: Long,
    val weekParity: String,
)

private fun SelectScheduleGridAll.toSourceRow() = ScheduleGridSourceRow(
    weekday = weekday,
    lessonNumber = lesson_number,
    startTime = start_time,
    endTime = end_time,
    groupName = group_name,
    studyGroupId = study_group_id,
    subjectName = subject_name,
    userSurname = user_surname,
    userName = user_name,
    patronymicUser = patronymic_user,
    roomNumber = room_number,
    timetableCellId = timetable_cell_id,
    weekParity = week_parity,
)
