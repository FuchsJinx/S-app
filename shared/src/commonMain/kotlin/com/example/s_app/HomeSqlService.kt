package com.example.s_app

import com.example.s_app.database.SelectRecentJournalActivity
import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase
import kotlin.math.round

enum class HomeEventKind {
    Grade,
    Absence,
    Homework,
}

data class HomeStatItem(
    val title: String,
    val value: String,
    val subtitle: String,
)

data class HomeSubjectGrade(
    val label: String,
    val subjectName: String,
    val average: Double,
)

data class HomeActivityEvent(
    val text: String,
    val timeLabel: String,
    val kind: HomeEventKind,
)

data class HomeUpcomingItem(
    val dateLabel: String,
    val title: String,
)

data class HomeDashboard(
    val schoolLabel: String,
    val academicYearLabel: String,
    val periodLabel: String?,
    val stats: List<HomeStatItem>,
    val subjectGrades: List<HomeSubjectGrade>,
    val recentEvents: List<HomeActivityEvent>,
    val upcomingEvents: List<HomeUpcomingItem>,
)

class HomeSqlService(
    private val database: SqlSchoolDatabase,
) {
    fun loadDashboard(): HomeDashboard {
        val queries = database.schoolDatabaseQueries
        val today = todayIsoDate()
        val weekday = isoWeekdayMonFirst(today).toLong()

        val academicYear = queries.selectCurrentAcademicYear().executeAsOneOrNull()
        val scheduleVersion = queries.selectActiveScheduleVersion().executeAsOneOrNull()
        val periodLabel = queries.selectPeriodLabelForDate(today, today).executeAsOneOrNull()

        val studentCount = queries.countStudents().executeAsOne().toInt()
        val classCount = queries.selectAllClasses().executeAsList().size
        val averageGrade = queries.selectSchoolAverageGrade().executeAsOneOrNull()?.average_grade
        val absencesToday = queries.countAbsencesOnDate(today).executeAsOne().toInt()
        val periodStart = queries.selectPeriodStartForDate(today, today).executeAsOneOrNull()
        val parity = weekParityDbValueForDate(today, periodStart)
        val scheduledToday = queries.countActiveTimetableCellsOnWeekday(weekday, parity).executeAsOne().toInt()
        val conductedToday = queries.countConductedLessonCellsOnDate(today).executeAsOne().toInt()

        val stats = listOf(
            HomeStatItem(
                title = "Учеников",
                value = studentCount.toString(),
                subtitle = "В $classCount ${classesWord(classCount)}",
            ),
            HomeStatItem(
                title = "Средний балл",
                value = formatAverage(averageGrade),
                subtitle = periodLabel?.let { "За $it" } ?: "По школе",
            ),
            HomeStatItem(
                title = "Пропуски",
                value = absencesToday.toString(),
                subtitle = "Сегодня по школе",
            ),
            HomeStatItem(
                title = "Уроков сегодня",
                value = conductedToday.toString(),
                subtitle = if (scheduledToday > 0) "Из $scheduledToday по расписанию" else "По расписанию",
            ),
        )

        val subjectGrades = queries.selectAverageGradeBySubject().executeAsList().map { row ->
            val name = row.subject_name
            HomeSubjectGrade(
                label = subjectShortLabel(row.short_name, name),
                subjectName = name,
                average = row.average_grade ?: 0.0,
            )
        }

        val recentEvents = queries.selectRecentJournalActivity().executeAsList()
            .mapNotNull { row -> mapRecentEvent(row) }
            .distinctBy { it.text }
            .take(5)

        val upcoming = buildList {
            queries.selectUpcomingScheduleEvents(today).executeAsList().forEach { row ->
                add(
                    row.replacement_date to HomeUpcomingItem(
                        dateLabel = formatDateRu(row.replacement_date),
                        title = scheduleEventTitle(
                            groupName = row.group_name,
                            subject = row.event_subject,
                            kind = row.replacement_kind,
                        ),
                    ),
                )
            }
            queries.selectUpcomingHomeworkEvents(today).executeAsList().forEach { row ->
                val classLabel = "${row.parallel}${row.class_letter}"
                add(
                    row.due_date_homework to HomeUpcomingItem(
                        dateLabel = formatDateRu(row.due_date_homework),
                        title = "Сдать ДЗ — $classLabel, ${row.subject_name}",
                    ),
                )
            }
        }
            .distinctBy { "${it.first}|${it.second.title}" }
            .sortedBy { it.first }
            .take(6)
            .map { it.second }

        return HomeDashboard(
            schoolLabel = scheduleVersion?.version_name ?: "Электронная школа",
            academicYearLabel = formatAcademicYearLabel(academicYear?.year_name, academicYear?.start_date, academicYear?.end_date),
            periodLabel = periodLabel,
            stats = stats,
            subjectGrades = subjectGrades,
            recentEvents = recentEvents,
            upcomingEvents = upcoming,
        )
    }

    private fun mapRecentEvent(row: SelectRecentJournalActivity): HomeActivityEvent? {
        val classLabel = "${row.parallel}${row.class_letter}"
        val studentName = listOf(row.user_surname, row.user_name, row.patronymic_user)
            .filterNotNull()
            .joinToString(" ")
        val dateLabel = formatDateRu(row.lesson_date)

        return when {
            row.grade_value != null -> HomeActivityEvent(
                text = "Оценка ${row.grade_value} по ${row.subject_name} — $classLabel",
                timeLabel = dateLabel,
                kind = HomeEventKind.Grade,
            )
            row.attendance_value == false -> HomeActivityEvent(
                text = "Пропуск: $studentName — ${row.subject_name}",
                timeLabel = dateLabel,
                kind = HomeEventKind.Absence,
            )
            !row.description_homework.isNullOrBlank() -> HomeActivityEvent(
                text = "Задано ДЗ по ${row.subject_name} — $classLabel",
                timeLabel = dateLabel,
                kind = HomeEventKind.Homework,
            )
            else -> null
        }
    }

    private fun scheduleEventTitle(groupName: String, subject: String, kind: String): String {
        val kindLabel = when (kind.lowercase()) {
            "cancelled", "отмена" -> "Отмена"
            "replacement", "замена" -> "Замена"
            else -> "Изменение"
        }
        return "$kindLabel — $groupName, $subject"
    }

    private fun subjectShortLabel(shortName: String?, subjectName: String): String {
        val short = shortName?.trim().orEmpty().removeSuffix(".")
        if (short.isNotBlank()) return short.take(6)
        return subjectName.take(5)
    }

    private fun formatAcademicYearLabel(yearName: String?, startDate: String?, endDate: String?): String {
        if (!yearName.isNullOrBlank()) {
            return yearName.replace('/', '–')
        }
        val startYear = startDate?.substringBefore("-")
        val endYear = endDate?.substringBefore("-")
        if (!startYear.isNullOrBlank() && !endYear.isNullOrBlank()) {
            return "$startYear–$endYear"
        }
        return "—"
    }

    private fun formatAverage(value: Double?): String {
        if (value == null || value.isNaN()) return "—"
        return (round(value * 10.0) / 10.0).toString()
    }

    private fun classesWord(count: Int): String = when {
        count % 100 in 11..14 -> "классах"
        count % 10 == 1 -> "классе"
        count % 10 in 2..4 -> "классах"
        else -> "классах"
    }
}
