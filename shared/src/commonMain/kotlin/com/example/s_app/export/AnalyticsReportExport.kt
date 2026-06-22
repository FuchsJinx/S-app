package com.example.s_app.export

import com.example.s_app.ClassPerformanceReport
import com.example.s_app.TeacherLoadReport
import com.example.s_app.todayIsoDate
import kotlin.math.round

object AnalyticsReportExport {

    fun buildTable(
        kind: AnalyticsExportKind,
        performance: List<ClassPerformanceReport>,
        loads: List<TeacherLoadReport>,
        metricTitle: String? = null,
    ): ReportTable = when (kind) {
        AnalyticsExportKind.ClassPerformance -> ReportTable(
            title = kind.title,
            subtitle = metricTitle?.let { "Показатель: $it" } ?: "",
            headers = listOf("Класс", "Средний балл", "Количество оценок", "Пропуски"),
            rows = performance.map { row ->
                listOf(
                    row.classTitle,
                    formatAverage(row.averageGrade),
                    row.gradeCount.toString(),
                    row.absenceCount.toString(),
                )
            },
        )
        AnalyticsExportKind.TeacherLoad -> ReportTable(
            title = kind.title,
            headers = listOf("Учитель", "Часов в неделю", "Предметы"),
            rows = loads.map { row ->
                listOf(
                    row.teacherName,
                    row.weeklyHours.toString(),
                    row.subjects.joinToString(", "),
                )
            },
        )
        AnalyticsExportKind.ClassDetail -> ReportTable(
            title = kind.title,
            subtitle = "Сводные показатели по всем классам",
            headers = listOf(
                "Класс",
                "Средний балл",
                "Оценок",
                "Пропусков",
                "Уровень успеваемости",
            ),
            rows = performance.map { row ->
                listOf(
                    row.classTitle,
                    formatAverage(row.averageGrade),
                    row.gradeCount.toString(),
                    row.absenceCount.toString(),
                    performanceLevel(row.averageGrade),
                )
            },
        )
        AnalyticsExportKind.AbsenceRisk -> ReportTable(
            title = kind.title,
            subtitle = "Классы с наибольшим количеством пропусков",
            headers = listOf("Класс", "Пропусков", "Оценок", "Риск"),
            rows = performance
                .sortedByDescending { it.absenceCount }
                .map { row ->
                    listOf(
                        row.classTitle,
                        row.absenceCount.toString(),
                        row.gradeCount.toString(),
                        when {
                            row.absenceCount >= 25 -> "Высокий"
                            row.absenceCount >= 10 -> "Средний"
                            else -> "Низкий"
                        },
                    )
                },
        )
        AnalyticsExportKind.TeacherMultiSubject -> ReportTable(
            title = kind.title,
            subtitle = "Количество предметов у учителей",
            headers = listOf("Учитель", "Предметов", "Предметы"),
            rows = loads
                .sortedByDescending { it.subjects.size }
                .map { row ->
                    listOf(
                        row.teacherName,
                        row.subjects.size.toString(),
                        row.subjects.joinToString(", "),
                    )
                },
        )
    }

    fun export(
        kind: AnalyticsExportKind,
        format: ExportFormat,
        performance: List<ClassPerformanceReport>,
        loads: List<TeacherLoadReport>,
        metricTitle: String? = null,
    ): ExportResult {
        val table = buildTable(kind, performance, loads, metricTitle)
        val stem = "${kind.filePrefix}_${timestamp()}"
        return PlatformReportExporter.export(table, format, stem)
    }

    private fun performanceLevel(average: Double): String = when {
        average >= 4.5 -> "Высокий"
        average >= 3.5 -> "Средний"
        average > 0 -> "Требует внимания"
        else -> "Нет данных"
    }

    private fun formatAverage(value: Double): String =
        (round(value * 10.0) / 10.0).toString()

    private fun timestamp(): String = todayIsoDate().replace("-", "")
}
