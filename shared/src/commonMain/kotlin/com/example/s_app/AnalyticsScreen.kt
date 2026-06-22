package com.example.s_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ExportFormat
import com.example.s_app.export.PlatformReportExporter
import com.example.s_app.export.ReportTable
import kotlin.math.round

private enum class AnalyticsReportType(val title: String) {
    GradeLedger("Ведомость оценок"),
    AttendanceLedger("Ведомость посещаемости"),
    StudentReportCard("Табель успеваемости учащегося"),
    SchoolSummary("Сводный отчёт (школа/параллель/класс)"),
    TeacherLoad("Нагрузка учителей"),
}

private enum class SummaryScope(val title: String) {
    School("По школе"),
    Parallel("По параллели"),
    Class("По классу"),
}

private enum class TermType(val title: String) {
    Quarter("Четверть"),
    Semester("Полугодие"),
}

private enum class SortMode(val title: String) {
    NameAsc("Название A-Я"),
    NameDesc("Название Я-A"),
    ValueDesc("По значению ↓"),
    ValueAsc("По значению ↑"),
}

private data class ChartBar(
    val label: String,
    val value: Double,
    val displayValue: String,
)

@Composable
fun AnalyticsScreen(analyticsSql: AnalyticsSqlService, refreshKey: Int = 0) {
    val performance = remember(refreshKey) { analyticsSql.classPerformance() }
    val loads = remember(refreshKey) { analyticsSql.teacherLoads() }
    val studentPerformance = remember(refreshKey) { analyticsSql.studentPerformance() }
    val classOptions = remember(performance) { performance.map { it.classTitle }.distinct().sorted() }
    val parallelOptions = remember(classOptions) { classOptions.mapNotNull { classParallel(it) }.distinct().sorted() }

    var reportType by remember { mutableStateOf(AnalyticsReportType.GradeLedger) }
    var summaryScope by remember { mutableStateOf(SummaryScope.School) }
    var termType by remember { mutableStateOf(TermType.Quarter) }
    var selectedClass by remember { mutableStateOf(classOptions.firstOrNull().orEmpty()) }
    var selectedParallel by remember { mutableStateOf(parallelOptions.firstOrNull()) }
    var selectedStudentId by remember { mutableStateOf(studentPerformance.firstOrNull()?.studentId) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SortMode.NameAsc) }

    var reportExpanded by remember { mutableStateOf(false) }
    var scopeExpanded by remember { mutableStateOf(false) }
    var termExpanded by remember { mutableStateOf(false) }
    var classExpanded by remember { mutableStateOf(false) }
    var parallelExpanded by remember { mutableStateOf(false) }
    var studentExpanded by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    fun setExportFeedback(result: com.example.s_app.export.ExportResult) {
        feedback = if (result.success) {
            successFeedback(buildString {
                append(result.message)
                result.filePath?.let { append("\n").append(it) }
            })
        } else {
            errorFeedback(result.message)
        }
    }

    fun currentTable(): ReportTable = buildCurrentReportTable(
        reportType = reportType,
        termType = termType,
        summaryScope = summaryScope,
        selectedClass = selectedClass,
        selectedParallel = selectedParallel,
        selectedStudentId = selectedStudentId,
        performance = performance,
        loads = loads,
        studentPerformance = studentPerformance,
        searchQuery = searchQuery,
        sortMode = sortMode,
    )

    fun exportCurrent(format: ExportFormat) {
        setExportFeedback(
            PlatformReportExporter.export(
                table = currentTable(),
                format = format,
                fileNameStem = "${reportType.title}_${todayIsoDate().replace("-", "")}",
            ),
        )
    }

    val filteredStudents = remember(studentPerformance, selectedClass, searchQuery) {
        studentPerformance
            .filter { selectedClass.isBlank() || it.classTitle == selectedClass }
            .filter { searchQuery.isBlank() || it.studentName.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredPerformance = remember(performance, summaryScope, selectedParallel, selectedClass, searchQuery) {
        performance.filter { row ->
            val byScope = when (summaryScope) {
                SummaryScope.School -> true
                SummaryScope.Parallel -> selectedParallel?.let { classParallel(row.classTitle) == it } ?: true
                SummaryScope.Class -> selectedClass.isBlank() || row.classTitle == selectedClass
            }
            byScope && (searchQuery.isBlank() || row.classTitle.contains(searchQuery.trim(), ignoreCase = true))
        }
    }

    val chartBars = remember(reportType, filteredStudents, filteredPerformance, loads, selectedStudentId, sortMode) {
        when (reportType) {
            AnalyticsReportType.GradeLedger -> sortStudents(filteredStudents, sortMode).map {
                ChartBar(it.studentName, it.averageGrade, formatAverage(it.averageGrade))
            }
            AnalyticsReportType.AttendanceLedger -> sortStudents(filteredStudents, sortMode).map {
                ChartBar(it.studentName, it.absenceCount.toDouble(), it.absenceCount.toString())
            }
            AnalyticsReportType.StudentReportCard -> filteredStudents
                .filter { selectedStudentId == null || it.studentId == selectedStudentId }
                .map { ChartBar(it.studentName, it.averageGrade, formatAverage(it.averageGrade)) }
            AnalyticsReportType.SchoolSummary -> sortPerformance(filteredPerformance, sortMode).map {
                ChartBar(it.classTitle, it.averageGrade, formatAverage(it.averageGrade))
            }
            AnalyticsReportType.TeacherLoad -> sortTeacherLoads(loads, sortMode).map {
                ChartBar(it.teacherName, it.weeklyHours.toDouble(), it.weeklyHours.toString())
            }
        }
    }

    ScreenScrollColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Аналитика", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "Ведомости, табели, сводные отчёты, экспорт в Excel/PDF, печать, фильтрация и сортировка",
                color = Color(0xFF6B7A90),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        AnalyticsFiltersCard(
            reportType = reportType,
            summaryScope = summaryScope,
            termType = termType,
            selectedClass = selectedClass,
            selectedParallel = selectedParallel,
            selectedStudentId = selectedStudentId,
            classOptions = classOptions,
            parallelOptions = parallelOptions,
            studentOptions = filteredStudents,
            searchQuery = searchQuery,
            sortMode = sortMode,
            reportExpanded = reportExpanded,
            scopeExpanded = scopeExpanded,
            termExpanded = termExpanded,
            classExpanded = classExpanded,
            parallelExpanded = parallelExpanded,
            studentExpanded = studentExpanded,
            sortExpanded = sortExpanded,
            onReportExpandedChange = { reportExpanded = it },
            onScopeExpandedChange = { scopeExpanded = it },
            onTermExpandedChange = { termExpanded = it },
            onClassExpandedChange = { classExpanded = it },
            onParallelExpandedChange = { parallelExpanded = it },
            onStudentExpandedChange = { studentExpanded = it },
            onSortExpandedChange = { sortExpanded = it },
            onReportTypeChange = { reportType = it; reportExpanded = false },
            onSummaryScopeChange = { summaryScope = it; scopeExpanded = false },
            onTermTypeChange = { termType = it; termExpanded = false },
            onClassChange = { selectedClass = it; classExpanded = false },
            onParallelChange = { selectedParallel = it; parallelExpanded = false },
            onStudentChange = { selectedStudentId = it; studentExpanded = false },
            onSearchQueryChange = { searchQuery = it },
            onSortModeChange = { sortMode = it; sortExpanded = false },
        )

        ReportExportSection(onExport = { exportCurrent(it) })

        val palette = LocalAppPalette.current
        InteractiveBarChartCard(
            title = when (reportType) {
                AnalyticsReportType.GradeLedger -> "Средний балл учащихся"
                AnalyticsReportType.AttendanceLedger -> "Количество пропусков"
                AnalyticsReportType.StudentReportCard -> "Средний балл"
                AnalyticsReportType.SchoolSummary -> "Средний балл по классам"
                AnalyticsReportType.TeacherLoad -> "Часов в неделю"
            },
            subtitle = "Нажмите на столбец для деталей",
            bars = chartBars.map {
                InteractiveChartBar(
                    id = it.label,
                    label = it.label,
                    value = it.value,
                    displayValue = it.displayValue,
                    detail = "${it.label}: ${it.displayValue}",
                )
            },
            barColor = when (reportType) {
                AnalyticsReportType.GradeLedger -> palette.chartBar
                AnalyticsReportType.AttendanceLedger -> palette.accentRed
                AnalyticsReportType.StudentReportCard -> palette.accentGreen
                AnalyticsReportType.SchoolSummary -> Color(0xFF8B5CF6)
                AnalyticsReportType.TeacherLoad -> Color(0xFF8B5CF6)
            },
        )

        Text("Детализация", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        when (reportType) {
            AnalyticsReportType.GradeLedger -> sortStudents(filteredStudents, sortMode).forEach { row ->
                AnalyticsDetailCard(
                    row.studentName,
                    listOf("Класс: ${row.classTitle}", "Средний балл: ${formatAverage(row.averageGrade)}", "Оценок: ${row.gradeCount}"),
                )
            }
            AnalyticsReportType.AttendanceLedger -> sortStudents(filteredStudents, sortMode).forEach { row ->
                AnalyticsDetailCard(
                    row.studentName,
                    listOf("Класс: ${row.classTitle}", "Пропусков: ${row.absenceCount}", "Оценок в журнале: ${row.gradeCount}"),
                )
            }
            AnalyticsReportType.StudentReportCard -> filteredStudents
                .filter { selectedStudentId == null || it.studentId == selectedStudentId }
                .forEach { row ->
                    AnalyticsDetailCard(
                        row.studentName,
                        listOf(
                            "Период: ${termType.title}",
                            "Класс: ${row.classTitle}",
                            "Средний балл: ${formatAverage(row.averageGrade)}",
                            "Количество оценок: ${row.gradeCount}",
                            "Пропусков: ${row.absenceCount}",
                            "Качество знаний: ${qualityPercent(row)}%",
                        ),
                    )
                }
            AnalyticsReportType.SchoolSummary -> sortPerformance(filteredPerformance, sortMode).forEach { row ->
                AnalyticsDetailCard(
                    row.classTitle,
                    listOf(
                        "Средний балл: ${formatAverage(row.averageGrade)}",
                        "Оценок: ${row.gradeCount}",
                        "Пропусков: ${row.absenceCount}",
                        "Риск пропусков: ${absenceRiskLabel(row.absenceCount)}",
                    ),
                )
            }
            AnalyticsReportType.TeacherLoad -> sortTeacherLoads(loads, sortMode).forEach { row ->
                AnalyticsDetailCard(
                    row.teacherName,
                    listOf(
                        "Часов в неделю: ${row.weeklyHours}",
                        "Предметы: ${row.subjects.joinToString()}",
                        "Количество предметов: ${row.subjects.size}",
                    ),
                )
            }
        }
    }

    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnalyticsFiltersCard(
    reportType: AnalyticsReportType,
    summaryScope: SummaryScope,
    termType: TermType,
    selectedClass: String,
    selectedParallel: Int?,
    selectedStudentId: Long?,
    classOptions: List<String>,
    parallelOptions: List<Int>,
    studentOptions: List<StudentPerformanceReport>,
    searchQuery: String,
    sortMode: SortMode,
    reportExpanded: Boolean,
    scopeExpanded: Boolean,
    termExpanded: Boolean,
    classExpanded: Boolean,
    parallelExpanded: Boolean,
    studentExpanded: Boolean,
    sortExpanded: Boolean,
    onReportExpandedChange: (Boolean) -> Unit,
    onScopeExpandedChange: (Boolean) -> Unit,
    onTermExpandedChange: (Boolean) -> Unit,
    onClassExpandedChange: (Boolean) -> Unit,
    onParallelExpandedChange: (Boolean) -> Unit,
    onStudentExpandedChange: (Boolean) -> Unit,
    onSortExpandedChange: (Boolean) -> Unit,
    onReportTypeChange: (AnalyticsReportType) -> Unit,
    onSummaryScopeChange: (SummaryScope) -> Unit,
    onTermTypeChange: (TermType) -> Unit,
    onClassChange: (String) -> Unit,
    onParallelChange: (Int?) -> Unit,
    onStudentChange: (Long?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortModeChange: (SortMode) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.filterCard),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Параметры отчётов", fontWeight = FontWeight.SemiBold)
            AppExposedDropdown(
                label = "Тип отчёта",
                selectedLabel = reportType.title,
                expanded = reportExpanded,
                onExpandedChange = onReportExpandedChange,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnalyticsReportType.entries.forEach { type ->
                    DropdownMenuItem(text = { Text(type.title) }, onClick = { onReportTypeChange(type) })
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                label = { Text("Фильтр по данным") },
                placeholder = { Text("Класс, ученик, учитель...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            AppExposedDropdown(
                label = "Сортировка",
                selectedLabel = sortMode.title,
                expanded = sortExpanded,
                onExpandedChange = onSortExpandedChange,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(text = { Text(mode.title) }, onClick = { onSortModeChange(mode) })
                }
            }

            if (reportType == AnalyticsReportType.SchoolSummary) {
                AppExposedDropdown(
                    label = "Срез отчёта",
                    selectedLabel = summaryScope.title,
                    expanded = scopeExpanded,
                    onExpandedChange = onScopeExpandedChange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SummaryScope.entries.forEach { scope ->
                        DropdownMenuItem(text = { Text(scope.title) }, onClick = { onSummaryScopeChange(scope) })
                    }
                }
            }
            if (reportType == AnalyticsReportType.SchoolSummary && summaryScope == SummaryScope.Parallel) {
                AppExposedDropdown(
                    label = "Параллель",
                    selectedLabel = selectedParallel?.toString() ?: "Все",
                    expanded = parallelExpanded,
                    onExpandedChange = onParallelExpandedChange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DropdownMenuItem(text = { Text("Все") }, onClick = { onParallelChange(null) })
                    parallelOptions.forEach { DropdownMenuItem(text = { Text(it.toString()) }, onClick = { onParallelChange(it) }) }
                }
            }
            if (
                reportType == AnalyticsReportType.GradeLedger ||
                reportType == AnalyticsReportType.AttendanceLedger ||
                (reportType == AnalyticsReportType.SchoolSummary && summaryScope == SummaryScope.Class) ||
                reportType == AnalyticsReportType.StudentReportCard
            ) {
                AppExposedDropdown(
                    label = "Класс",
                    selectedLabel = selectedClass.ifBlank { "Все классы" },
                    expanded = classExpanded,
                    onExpandedChange = onClassExpandedChange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (reportType != AnalyticsReportType.StudentReportCard) {
                        DropdownMenuItem(text = { Text("Все классы") }, onClick = { onClassChange("") })
                    }
                    classOptions.forEach { classTitle ->
                        DropdownMenuItem(text = { Text(classTitle) }, onClick = { onClassChange(classTitle) })
                    }
                }
            }
            if (reportType == AnalyticsReportType.StudentReportCard) {
                AppExposedDropdown(
                    label = "Учащийся",
                    selectedLabel = studentOptions.firstOrNull { it.studentId == selectedStudentId }?.studentName ?: "Выберите",
                    expanded = studentExpanded,
                    onExpandedChange = onStudentExpandedChange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    studentOptions.forEach { student ->
                        DropdownMenuItem(text = { Text(student.studentName) }, onClick = { onStudentChange(student.studentId) })
                    }
                }
                AppExposedDropdown(
                    label = "Период",
                    selectedLabel = termType.title,
                    expanded = termExpanded,
                    onExpandedChange = onTermExpandedChange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TermType.entries.forEach { term ->
                        DropdownMenuItem(text = { Text(term.title) }, onClick = { onTermTypeChange(term) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsDetailCard(title: String, lines: List<String>) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = palette.detailCard),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            lines.forEach { Text(it, fontSize = 13.sp, color = palette.textMuted) }
        }
    }
}

@Composable
private fun ReportExportSection(
    onExport: (ExportFormat) -> Unit,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Действия с отчётом", fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text(
                "Экспорт в Excel, Word и PDF, фильтрация и сортировка",
                fontSize = 12.sp,
                color = palette.textMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onExport(ExportFormat.Excel) }) { Text("Экспорт Excel") }
                OutlinedButton(onClick = { onExport(ExportFormat.Word) }) { Text("Экспорт Word") }
                OutlinedButton(onClick = { onExport(ExportFormat.Pdf) }) { Text("Экспорт PDF") }
            }
        }
    }
}

private fun formatAverage(value: Double): String =
    (round(value * 10.0) / 10.0).toString()

private fun absenceRiskLabel(absences: Int): String = when {
    absences >= 25 -> "Высокий"
    absences >= 10 -> "Средний"
    else -> "Низкий"
}

private fun classParallel(classTitle: String): Int? =
    classTitle.takeWhile { it.isDigit() }.toIntOrNull()

private fun qualityPercent(student: StudentPerformanceReport): Int {
    if (student.gradeCount == 0) return 0
    return ((student.qualityGradeCount.toDouble() / student.gradeCount.toDouble()) * 100.0).toInt()
}

private fun sortStudents(rows: List<StudentPerformanceReport>, mode: SortMode): List<StudentPerformanceReport> = when (mode) {
    SortMode.NameAsc -> rows.sortedBy { it.studentName }
    SortMode.NameDesc -> rows.sortedByDescending { it.studentName }
    SortMode.ValueDesc -> rows.sortedByDescending { it.averageGrade }
    SortMode.ValueAsc -> rows.sortedBy { it.averageGrade }
}

private fun sortPerformance(rows: List<ClassPerformanceReport>, mode: SortMode): List<ClassPerformanceReport> = when (mode) {
    SortMode.NameAsc -> rows.sortedBy { it.classTitle }
    SortMode.NameDesc -> rows.sortedByDescending { it.classTitle }
    SortMode.ValueDesc -> rows.sortedByDescending { it.averageGrade }
    SortMode.ValueAsc -> rows.sortedBy { it.averageGrade }
}

private fun sortTeacherLoads(rows: List<TeacherLoadReport>, mode: SortMode): List<TeacherLoadReport> = when (mode) {
    SortMode.NameAsc -> rows.sortedBy { it.teacherName }
    SortMode.NameDesc -> rows.sortedByDescending { it.teacherName }
    SortMode.ValueDesc -> rows.sortedByDescending { it.weeklyHours }
    SortMode.ValueAsc -> rows.sortedBy { it.weeklyHours }
}

private fun buildCurrentReportTable(
    reportType: AnalyticsReportType,
    termType: TermType,
    summaryScope: SummaryScope,
    selectedClass: String,
    selectedParallel: Int?,
    selectedStudentId: Long?,
    performance: List<ClassPerformanceReport>,
    loads: List<TeacherLoadReport>,
    studentPerformance: List<StudentPerformanceReport>,
    searchQuery: String,
    sortMode: SortMode,
): ReportTable = when (reportType) {
    AnalyticsReportType.GradeLedger -> {
        val rows = sortStudents(
            studentPerformance
                .filter { selectedClass.isBlank() || it.classTitle == selectedClass }
                .filter { searchQuery.isBlank() || it.studentName.contains(searchQuery, ignoreCase = true) },
            sortMode,
        )
        ReportTable(
            title = "Ведомость оценок",
            subtitle = if (selectedClass.isBlank()) "Все классы" else "Класс: $selectedClass",
            headers = listOf("Учащийся", "Класс", "Средний балл", "Оценок"),
            rows = rows.map { listOf(it.studentName, it.classTitle, formatAverage(it.averageGrade), it.gradeCount.toString()) },
        )
    }
    AnalyticsReportType.AttendanceLedger -> {
        val rows = sortStudents(
            studentPerformance
                .filter { selectedClass.isBlank() || it.classTitle == selectedClass }
                .filter { searchQuery.isBlank() || it.studentName.contains(searchQuery, ignoreCase = true) },
            sortMode,
        )
        ReportTable(
            title = "Ведомость посещаемости",
            subtitle = if (selectedClass.isBlank()) "Все классы" else "Класс: $selectedClass",
            headers = listOf("Учащийся", "Класс", "Пропусков", "Оценок"),
            rows = rows.map { listOf(it.studentName, it.classTitle, it.absenceCount.toString(), it.gradeCount.toString()) },
        )
    }
    AnalyticsReportType.StudentReportCard -> {
        val row = studentPerformance.firstOrNull { it.studentId == selectedStudentId }
        ReportTable(
            title = "Табель успеваемости учащегося",
            subtitle = "Период: ${termType.title}",
            headers = listOf("Учащийся", "Класс", "Средний балл", "Оценок", "Пропусков", "Качество знаний"),
            rows = row?.let {
                listOf(
                    listOf(
                        it.studentName,
                        it.classTitle,
                        formatAverage(it.averageGrade),
                        it.gradeCount.toString(),
                        it.absenceCount.toString(),
                        "${qualityPercent(it)}%",
                    ),
                )
            } ?: emptyList(),
        )
    }
    AnalyticsReportType.SchoolSummary -> {
        val rows = sortPerformance(
            performance.filter { row ->
                val scopeOk = when (summaryScope) {
                    SummaryScope.School -> true
                    SummaryScope.Parallel -> selectedParallel?.let { classParallel(row.classTitle) == it } ?: true
                    SummaryScope.Class -> selectedClass.isBlank() || row.classTitle == selectedClass
                }
                scopeOk && (searchQuery.isBlank() || row.classTitle.contains(searchQuery, ignoreCase = true))
            },
            sortMode,
        )
        ReportTable(
            title = "Сводный отчёт об успеваемости и качестве знаний",
            subtitle = summaryScope.title,
            headers = listOf("Класс", "Средний балл", "Оценок", "Пропусков", "Риск пропусков"),
            rows = rows.map {
                listOf(
                    it.classTitle,
                    formatAverage(it.averageGrade),
                    it.gradeCount.toString(),
                    it.absenceCount.toString(),
                    absenceRiskLabel(it.absenceCount),
                )
            },
        )
    }
    AnalyticsReportType.TeacherLoad -> {
        val rows = sortTeacherLoads(
            loads.filter { searchQuery.isBlank() || it.teacherName.contains(searchQuery, ignoreCase = true) },
            sortMode,
        )
        ReportTable(
            title = "Нагрузка учителей",
            headers = listOf("Учитель", "Часов в неделю", "Предметы"),
            rows = rows.map { listOf(it.teacherName, it.weeklyHours.toString(), it.subjects.joinToString(", ")) },
        )
    }
}
