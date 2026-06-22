package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ExportFormat
import com.example.s_app.export.PlatformReportExporter
import com.example.s_app.export.ReportTable
import com.example.s_app.export.ReportTableStyle

@Composable
fun ScheduleScreen(
    scheduleSql: ScheduleSqlService,
    session: Session? = null,
    refreshKey: Int = 0,
) {
    val isFamilyView = session?.isFamilyView() == true
    if (isFamilyView) {
        FamilyScheduleScreen(scheduleSql = scheduleSql, session = session!!, refreshKey = refreshKey)
        return
    }
    StaffScheduleScreen(scheduleSql = scheduleSql, refreshKey = refreshKey)
}

@Composable
private fun FamilyScheduleScreen(
    scheduleSql: ScheduleSqlService,
    session: Session,
    refreshKey: Int,
) {
    val children = session.user.linkedStudents
    var selectedChildId by remember(children) {
        mutableLongStateOf(children.firstOrNull()?.studentId ?: 0L)
    }
    val activeStudentId = when (session.user.role) {
        UserRole.Student -> session.linkedStudentIds().firstOrNull() ?: 0L
        UserRole.Parent -> selectedChildId
        else -> 0L
    }
    val schedule = remember(refreshKey, activeStudentId) {
        if (activeStudentId > 0L) scheduleSql.loadWeeklyScheduleForStudent(activeStudentId)
        else null
    }
    val scheduleContext = remember(refreshKey) { scheduleSql.loadScheduleContext() }
    var search by remember { mutableStateOf("") }
    var showReplacements by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    val replacementDates = remember(refreshKey) { scheduleSql.loadReplacementDates() }
    var selectedReplacementDate by remember(refreshKey, replacementDates) {
        mutableStateOf(replacementDates.firstOrNull().orEmpty())
    }
    val replacements = remember(refreshKey, selectedReplacementDate, activeStudentId) {
        if (selectedReplacementDate.isBlank() || activeStudentId <= 0L) emptyList()
        else scheduleSql.loadReplacementsForStudent(activeStudentId, selectedReplacementDate)
    }
    val replacementDateLabel = remember(selectedReplacementDate) {
        if (selectedReplacementDate.isBlank()) "—"
        else formatScheduleDateRu(selectedReplacementDate)
    }

    ScreenScrollColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdaptiveHeaderRow(
            leading = {
                Column {
                    Text(
                        "Расписание занятий",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        buildString {
                            append(scheduleContext.academicYearLabel)
                            scheduleContext.periodLabel?.let { append(" · ").append(it) }
                            schedule?.let { append(" · ").append(it.classLabel) }
                        },
                        color = Color(0xFF6B7A90),
                    )
                }
            },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (schedule != null && schedule.timeRows.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val result = exportWeeklyScheduleToExcel(schedule, scheduleContext)
                                feedback = exportFeedback(result)
                            },
                        ) {
                            Text("Выгрузить расписание (Excel)")
                        }
                    }
                    OutlinedButton(onClick = { showReplacements = true }) {
                        Text("Замены")
                    }
                }
            },
        )

        if (session.user.role == UserRole.Parent && children.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                children.forEach { child ->
                    FilterChip(
                        selected = selectedChildId == child.studentId,
                        onClick = { selectedChildId = child.studentId },
                        label = { Text(child.fullName) },
                    )
                }
            }
        }

        ScreenSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Поиск по предмету, учителю, кабинету...",
        )

        when {
            children.isEmpty() -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Не найдены ученики, привязанные к этому аккаунту.",
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            schedule == null || schedule.timeRows.isEmpty() -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("Расписание пока не заполнено.", modifier = Modifier.padding(16.dp))
                }
            }
            else -> {
                WeeklyScheduleGridCard(
                    schedule = schedule,
                    searchQuery = search,
                )
            }
        }
    }

    if (showReplacements) {
        ScheduleReplacementsDialog(
            replacementDateLabel = replacementDateLabel,
            selectedReplacementDate = selectedReplacementDate,
            replacements = replacements,
            showExport = replacements.isNotEmpty(),
            onDateChange = { selectedReplacementDate = it },
            onExport = {
                val result = exportReplacementsToExcel(replacements, selectedReplacementDate)
                feedback = exportFeedback(result)
            },
            onDismiss = { showReplacements = false },
        )
    }
    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@Composable
private fun StaffScheduleScreen(scheduleSql: ScheduleSqlService, refreshKey: Int) {
    var showReplacements by remember { mutableStateOf(false) }
    var weekFilter by remember { mutableStateOf(ScheduleWeekFilter.All) }
    val grid = remember(refreshKey, weekFilter) { scheduleSql.loadScheduleGrid(weekFilter = weekFilter) }
    val scheduleContext = remember(refreshKey) { scheduleSql.loadScheduleContext() }
    val replacementDates = remember(refreshKey) { scheduleSql.loadReplacementDates() }
    var selectedReplacementDate by remember(refreshKey, replacementDates) {
        mutableStateOf(replacementDates.firstOrNull().orEmpty())
    }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    var search by remember { mutableStateOf("") }
    val replacements = remember(refreshKey, selectedReplacementDate) {
        if (selectedReplacementDate.isBlank()) emptyList()
        else scheduleSql.loadReplacements(selectedReplacementDate)
    }
    val replacementDateLabel = remember(selectedReplacementDate) {
        if (selectedReplacementDate.isBlank()) "—"
        else formatScheduleDateRu(selectedReplacementDate)
    }

    ScreenScrollColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AdaptiveHeaderRow(
            leading = {
                Column {
                    Text("Расписание занятий", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append(scheduleContext.academicYearLabel)
                            scheduleContext.periodLabel?.let { append(" · ").append(it) }
                            append(" · ").append(grid.activeWeekParityLabel)
                        },
                        color = Color(0xFF6B7A90),
                    )
                }
            },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val result = exportScheduleToExcel(grid, scheduleContext)
                            feedback = exportFeedback(result)
                        },
                    ) {
                        Text("Выгрузить расписание (Excel)")
                    }
                    OutlinedButton(onClick = { showReplacements = true }) {
                        Text("Замены")
                    }
                }
            },
        )

        ScreenSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Поиск по предмету, учителю, кабинету...",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScheduleWeekFilter.entries.forEach { filter ->
                FilterChip(
                    selected = weekFilter == filter,
                    onClick = { weekFilter = filter },
                    label = { Text(filter.label) },
                )
            }
        }

        if (grid.groupColumns.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("Расписание пока не заполнено.", modifier = Modifier.padding(16.dp))
            }
        } else {
            ScheduleGridCard(
                grid = grid,
                searchQuery = search,
                highlightParity = grid.highlightParity,
            )
        }
    }

    if (showReplacements) {
        ScheduleReplacementsDialog(
            replacementDateLabel = replacementDateLabel,
            selectedReplacementDate = selectedReplacementDate,
            replacements = replacements,
            showExport = true,
            onDateChange = { selectedReplacementDate = it },
            onExport = {
                val result = exportReplacementsToExcel(replacements, selectedReplacementDate)
                feedback = exportFeedback(result)
            },
            onDismiss = { showReplacements = false },
        )
    }
    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@Composable
private fun ScheduleReplacementsDialog(
    replacementDateLabel: String,
    selectedReplacementDate: String,
    replacements: List<ReplacementRow>,
    showExport: Boolean,
    onDateChange: (String) -> Unit,
    onExport: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Изменения в расписании на $replacementDateLabel",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                AppDatePickerField(
                    label = "Дата замен",
                    isoDate = selectedReplacementDate.ifBlank { todayIsoDate() },
                    onDateChange = onDateChange,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minWidth = 320.dp, maxHeight = 620.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showExport) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onExport) {
                            Text("Выгрузить замены в Excel")
                        }
                    }
                }
                ReplacementsTable(replacements)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

@Composable
private fun ReplacementsTable(rows: List<ReplacementRow>) {
    val palette = LocalAppPalette.current
    val borderColor = palette.onPaper
    val headerBg = palette.paperHeaderBackground

    if (rows.isEmpty()) {
        Text("На выбранную дату замен нет.", color = palette.onPaperMuted)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        Row {
            ReplacementHeaderCell("ГРУППА", 120.dp, headerBg, borderColor)
            ReplacementHeaderCell("ПАРА", 64.dp, headerBg, borderColor)
            ReplacementHeaderCell("ВМЕСТО", 200.dp, headerBg, borderColor)
            ReplacementHeaderCell("ЗАМЕНА", 200.dp, headerBg, borderColor)
            ReplacementHeaderCell("кабинет", 72.dp, headerBg, borderColor)
        }

        val grouped = rows.groupBy { it.groupName }
        grouped.forEach { (group, groupRows) ->
            val blockHeight = 52.dp * groupRows.size
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(blockHeight)
                        .border(1.dp, borderColor)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(group, fontWeight = FontWeight.Medium, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                Column {
                    groupRows.forEach { row ->
                        Row {
                            ReplacementBodyCell(row.lessonLabel, 64.dp, borderColor, TextAlign.Center)
                            ReplacementBodyCell(row.insteadOf, 200.dp, borderColor)
                            ReplacementBodyCell(
                                row.replacement,
                                200.dp,
                                borderColor,
                                highlight = row.replacement == "нет",
                            )
                            ReplacementBodyCell(row.room, 72.dp, borderColor, TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplacementHeaderCell(text: String, width: androidx.compose.ui.unit.Dp, background: Color, borderColor: Color) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .border(1.dp, borderColor)
            .background(background)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.Center, color = palette.onPaper)
    }
}

@Composable
private fun ReplacementBodyCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    borderColor: Color,
    align: TextAlign = TextAlign.Start,
    highlight: Boolean = false,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(52.dp)
            .border(1.dp, borderColor)
            .background(palette.paperBackground)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.TopStart,
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            textAlign = align,
            color = if (highlight) palette.accentRed else palette.onPaper,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun formatScheduleDateRu(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    return "${parts[2]}.${parts[1]}.${parts[0]}"
}

private fun exportWeeklyScheduleToExcel(
    schedule: WeeklyScheduleData,
    context: ScheduleContext,
): com.example.s_app.export.ExportResult {
    val headers = buildList {
        add("Пара")
        add("Время")
        schedule.weekdays.forEach { weekday ->
            add(scheduleDayNames[weekday] ?: "День $weekday")
        }
    }
    val rows = schedule.timeRows.map { row ->
        buildList {
            add(row.lessonNumber.toString())
            add(row.timeLabel)
            schedule.weekdays.forEach { weekday ->
                add(schedule.cells[weekday to row.lessonNumber]?.formatForExport() ?: "—")
            }
        }
    }
    val table = ReportTable(
        title = "Расписание · ${schedule.studentLabel}",
        subtitle = buildString {
            append(context.academicYearLabel)
            context.periodLabel?.let { append(" · ").append(it) }
            append(" · ").append(schedule.classLabel)
            append(" · ").append(schedule.activeWeekParityLabel)
        },
        headers = headers,
        rows = rows,
        style = ReportTableStyle.ScheduleGrid,
    )
    return PlatformReportExporter.export(
        table = table,
        format = ExportFormat.Excel,
        fileNameStem = "Расписание_${schedule.studentLabel.replace(" ", "_")}_${todayIsoDate().replace("-", "")}",
    )
}

private fun exportScheduleToExcel(grid: ScheduleGridData, context: ScheduleContext): com.example.s_app.export.ExportResult {
    val headers = buildList {
        add("День")
        add("Пара")
        add("Время")
        addAll(grid.groupColumns)
    }
    val rows = grid.rowsByDay.toSortedMap().flatMap { (weekday, dayRows) ->
        dayRows.map { row ->
            buildList {
                add(scheduleDayNames[weekday] ?: weekday.toString())
                add(row.lessonNumber.toString())
                add(row.timeLabel)
                addAll(grid.groupColumns.map { group ->
                    row.cellsByGroup[group]?.formatForExport() ?: "—"
                })
            }
        }
    }
    val table = ReportTable(
        title = "Расписание занятий",
        subtitle = "${context.academicYearLabel}${context.periodLabel?.let { " · $it" } ?: ""} · ${grid.activeWeekParityLabel}",
        headers = headers,
        rows = rows,
        style = ReportTableStyle.ScheduleGrid,
    )
    return PlatformReportExporter.export(
        table = table,
        format = ExportFormat.Excel,
        fileNameStem = "Расписание_${todayIsoDate().replace("-", "")}",
    )
}

private fun exportReplacementsToExcel(rows: List<ReplacementRow>, date: String): com.example.s_app.export.ExportResult {
    val table = ReportTable(
        title = "Замены расписания",
        subtitle = if (date.isBlank()) "" else "Дата: ${formatScheduleDateRu(date)}",
        headers = listOf("Группа", "Пара", "Вместо", "Замена", "Кабинет"),
        rows = rows.map { row ->
            listOf(
                row.groupName,
                row.lessonLabel,
                row.insteadOf,
                row.replacement,
                row.room,
            )
        },
        style = ReportTableStyle.Replacements,
    )
    return PlatformReportExporter.export(
        table = table,
        format = ExportFormat.Excel,
        fileNameStem = "Замены_${todayIsoDate().replace("-", "")}",
    )
}

private fun exportFeedback(result: com.example.s_app.export.ExportResult): AppFeedbackState =
    if (result.success) {
        successFeedback(
            message = buildString {
                append(result.message)
                result.filePath?.let { append("\n").append(it) }
            },
        )
    } else {
        errorFeedback(result.message)
    }
