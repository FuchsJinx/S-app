package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.s_app.export.ReportTable
import androidx.compose.ui.unit.sp

data class AttendanceFilter(
    val classId: Long,
    val periodDate: String,
    val studentQuery: String = "",
)

@Composable
fun AttendanceScreen(
    attendanceSql: AttendanceSqlService,
    session: Session? = null,
    refreshKey: Int = 0,
    onMutated: () -> Unit = {},
) {
    val isFamilyView = session?.isFamilyView() == true
    val children = session?.user?.linkedStudents.orEmpty()
    var selectedChildId by remember(children) {
        mutableLongStateOf(children.firstOrNull()?.studentId ?: 0L)
    }
    val scopedStudentIds = remember(session, selectedChildId) {
        when (session?.user?.role) {
            UserRole.Student -> session.linkedStudentIds().toSet()
            UserRole.Parent -> setOf(selectedChildId).filter { it > 0L }.toSet()
            else -> emptySet()
        }
    }
    val lockedClassId = remember(session, selectedChildId) {
        when (session?.user?.role) {
            UserRole.Student -> session.user.linkedStudents.firstOrNull()?.classId
            UserRole.Parent -> children.find { it.studentId == selectedChildId }?.classId
            else -> null
        }
    }

    val groups = remember(refreshKey) { attendanceSql.loadGroups() }
    val defaultMonthYear = remember(refreshKey) { attendanceSql.defaultMonthYear() }
    val defaultPeriodDate = remember(defaultMonthYear) {
        isoDateFromParts(defaultMonthYear.year, defaultMonthYear.month, 1)
    }

    var selectedClassId by remember(groups, lockedClassId) {
        mutableLongStateOf(lockedClassId ?: groups.firstOrNull()?.id ?: 1L)
    }
    var monthOffset by remember { mutableIntStateOf(0) }
    var appliedFilter by remember { mutableStateOf<AttendanceFilter?>(null) }
    var filterDialogOpen by remember { mutableStateOf(false) }
    var inlineSearch by remember { mutableStateOf("") }
    var exportFeedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    var dayDialogOpen by remember { mutableStateOf(false) }
    var dayDialogStudentName by remember { mutableStateOf("") }
    var dayDialogDay by remember { mutableIntStateOf(1) }
    var dayDialogLessons by remember { mutableStateOf<List<AttendanceLessonRow>>(emptyList()) }

    val anchorPeriodDate = appliedFilter?.periodDate ?: defaultPeriodDate
    val (anchorMonth, anchorYear) = monthYearFromIso(anchorPeriodDate)
    val (selectedMonth, selectedYear) = shiftMonthYear(anchorMonth, anchorYear, monthOffset)
    val studentQuery = appliedFilter?.studentQuery.orEmpty().trim().ifBlank { inlineSearch.trim() }
    val effectiveClassId = lockedClassId ?: appliedFilter?.classId ?: selectedClassId

    val grid = remember(refreshKey, effectiveClassId, selectedMonth, selectedYear) {
        attendanceSql.loadMonthlyGrid(effectiveClassId, selectedMonth, selectedYear)
    }

    val scopedStudents = remember(grid.students, scopedStudentIds, isFamilyView) {
        if (!isFamilyView || scopedStudentIds.isEmpty()) grid.students
        else grid.students.filter { it.id in scopedStudentIds }
    }

    val filteredStudents = remember(scopedStudents, studentQuery) {
        if (studentQuery.isBlank()) scopedStudents
        else scopedStudents.filter { it.fullName.contains(studentQuery, ignoreCase = true) }
    }

    val selectedGroupLabel = groups.firstOrNull { it.id == effectiveClassId }?.label ?: "—"

    ScreenScrollColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AttendanceHeader(
            showExport = true,
            onFilterClick = { filterDialogOpen = true },
            onExport = {
                val studentLabel = filteredStudents.singleOrNull()?.fullName
                val fileStem = if (isFamilyView && !studentLabel.isNullOrBlank()) {
                    "Посещаемость_${studentLabel.replace(" ", "_")}_${todayIsoDate().replace("-", "")}"
                } else {
                    "Посещаемость_${todayIsoDate().replace("-", "")}"
                }
                val headers = buildList {
                    add("Ученик")
                    for (day in 1..grid.daysInMonth) add(day.toString())
                }
                val rows = filteredStudents.map { student ->
                    buildList {
                        add(student.fullName)
                        for (day in 1..grid.daysInMonth) {
                            add(grid.missedCounts[student.id to day]?.toString() ?: "")
                        }
                    }
                }
                exportFeedback = exportFeedbackFromResult(
                    exportTableToExcel(
                        ReportTable(
                            title = buildString {
                                append("Посещаемость · $selectedGroupLabel")
                                if (isFamilyView && !studentLabel.isNullOrBlank()) append(" · ").append(studentLabel)
                            },
                            subtitle = formatMonthYearTitle(selectedMonth, selectedYear),
                            headers = headers,
                            rows = rows,
                        ),
                        fileStem,
                    ),
                )
            },
        )

        if (session?.user?.role == UserRole.Parent && children.size > 1) {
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
            value = inlineSearch,
            onValueChange = { inlineSearch = it },
            placeholder = "Поиск ученика по ФИО...",
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.filterCard),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AttendancePeriodNavRow(
                    month = selectedMonth,
                    year = selectedYear,
                    classLabel = selectedGroupLabel,
                    filterActive = appliedFilter != null,
                    onPrev = { monthOffset -= 1 },
                    onNext = { monthOffset += 1 },
                )
                if (studentQuery.isNotBlank()) {
                    Text(
                        "Фильтр по ФИО: $studentQuery",
                        color = Color(0xFF8A97A8),
                        fontSize = 13.sp,
                    )
                }
            }
        }

        AttendanceGridCard(
            students = filteredStudents,
            totalCount = filteredStudents.size,
            daysInMonth = grid.daysInMonth,
            missedCounts = grid.missedCounts,
            onCellClick = { studentId, studentName, day ->
                val date = isoDateFromParts(selectedYear, selectedMonth, day)
                val detail = attendanceSql.loadDayDetail(effectiveClassId, studentId, date)
                dayDialogStudentName = studentName
                dayDialogDay = day
                dayDialogLessons = detail.lessons
                dayDialogOpen = true
            },
        )
    }

    if (dayDialogOpen) {
        AttendanceDayDialog(
            studentName = dayDialogStudentName,
            dateLabel = formatDateRu(isoDateFromParts(selectedYear, selectedMonth, dayDialogDay)),
            lessons = dayDialogLessons,
            onDismiss = { dayDialogOpen = false },
        )
    }

    if (filterDialogOpen) {
        AttendanceFilterDialog(
            groups = groups,
            lockClassId = if (isFamilyView) lockedClassId else null,
            initial = appliedFilter ?: AttendanceFilter(
                classId = effectiveClassId,
                periodDate = isoDateFromParts(selectedYear, selectedMonth, 1),
                studentQuery = studentQuery,
            ),
            onDismiss = { filterDialogOpen = false },
            onApply = { filter ->
                appliedFilter = filter
                selectedClassId = filter.classId
                monthOffset = 0
                filterDialogOpen = false
            },
            onReset = {
                appliedFilter = null
                selectedClassId = lockedClassId ?: groups.firstOrNull()?.id ?: 1L
                monthOffset = 0
                filterDialogOpen = false
            },
        )
    }

    AppFeedbackDialog(feedback = exportFeedback, onDismiss = { exportFeedback = null })
}

@Composable
private fun AttendanceHeader(
    showExport: Boolean = true,
    onFilterClick: () -> Unit,
    onExport: () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    val titleBlock: @Composable () -> Unit = {
        Column(modifier = Modifier.widthIn(min = 180.dp)) {
            Text(
                "Посещаемость",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Данные из журнала, только просмотр",
                color = Color(0xFF6B7A90),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val actions: @Composable () -> Unit = {
        AdaptiveHorizontalRow {
            OutlinedButton(onClick = onFilterClick) { Text("Фильтр") }
            if (showExport) {
                ScreenExcelExportButton(onClick = onExport, label = "Отчёт в Excel")
            }
        }
    }

    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            titleBlock()
            actions()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f, fill = false)) { titleBlock() }
            actions()
        }
    }
}

@Composable
private fun AttendancePeriodNavRow(
    month: Int,
    year: Int,
    classLabel: String,
    filterActive: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AttendanceNavButton("‹", onClick = onPrev)
                Text(formatMonthYearTitle(month, year), fontWeight = FontWeight.Medium)
                AttendanceNavButton("›", onClick = onNext)
                if (filterActive) {
                    Text("(фильтр)", color = Color(0xFF8A97A8), fontSize = 12.sp)
                }
            }
            Text("Класс: $classLabel", color = Color(0xFF5B6B82), style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AttendanceNavButton("‹", onClick = onPrev)
                Text(formatMonthYearTitle(month, year), fontWeight = FontWeight.Medium)
                AttendanceNavButton("›", onClick = onNext)
                if (filterActive) {
                    Text("(фильтр)", color = Color(0xFF8A97A8), fontSize = 12.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Класс: ", color = Color(0xFF8A97A8), style = MaterialTheme.typography.bodyMedium)
                Text(classLabel, color = Color(0xFF2F6FED), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AttendanceNavButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(1.dp, Color(0xFFD8E2EE), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 18.sp, color = Color(0xFF5B6B82))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceFilterDialog(
    groups: List<AttendanceGroup>,
    initial: AttendanceFilter,
    lockClassId: Long? = null,
    onDismiss: () -> Unit,
    onApply: (AttendanceFilter) -> Unit,
    onReset: () -> Unit,
) {
    var classId by remember { mutableLongStateOf(lockClassId ?: initial.classId) }
    var periodDate by remember { mutableStateOf(initial.periodDate) }
    var studentQuery by remember { mutableStateOf(initial.studentQuery) }
    var classExpanded by remember { mutableStateOf(false) }

    val classLabel = groups.firstOrNull { it.id == classId }?.label ?: "—"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Фильтр посещаемости") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (lockClassId == null) {
                    AppExposedDropdown(
                        label = "Класс",
                        selectedLabel = classLabel,
                        expanded = classExpanded,
                        onExpandedChange = { classExpanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        groups.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.label) },
                                onClick = {
                                    classId = group.id
                                    classExpanded = false
                                },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = classLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Класс") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                AppDatePickerField(
                    label = "Месяц",
                    isoDate = periodDate,
                    onDateChange = { periodDate = it },
                )
                OutlinedTextField(
                    value = studentQuery,
                    onValueChange = { studentQuery = it },
                    label = { Text("Ученик (поиск по ФИО)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        AttendanceFilter(
                            classId = classId,
                            periodDate = periodDate,
                            studentQuery = studentQuery.trim(),
                        ),
                    )
                },
            ) { Text("Применить") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onReset) { Text("Сбросить") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        },
    )
}

@Composable
private fun AttendanceGridCard(
    students: List<AttendanceStudentRow>,
    totalCount: Int,
    daysInMonth: Int,
    missedCounts: Map<Pair<Long, Int>, Int?>,
    onCellClick: (Long, String, Int) -> Unit,
) {
    val palette = LocalAppPalette.current
    val borderColor = palette.border
    val headerBg = palette.paperHeaderBackground
    val nameWidth = 260.dp
    val dayWidth = 36.dp

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                "ФИО обучающегося ($totalCount)",
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (students.isEmpty()) {
                Text(
                    "Нет учеников по выбранному фильтру",
                    color = Color(0xFF8A97A8),
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Column {
                    Row {
                        AttendanceHeaderCell("ФИО обучающегося", nameWidth, headerBg, borderColor, TextAlign.Start)
                        (1..daysInMonth).forEach { day ->
                            AttendanceHeaderCell(day.toString(), dayWidth, headerBg, borderColor, TextAlign.Center)
                        }
                    }
                    students.forEach { student ->
                        HorizontalDivider(color = borderColor, thickness = 1.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AttendanceNameCell(student.fullName, nameWidth, borderColor)
                            (1..daysInMonth).forEach { day ->
                                val missed = missedCounts[student.id to day]
                                AttendanceDayCell(
                                    missedCount = missed,
                                    width = dayWidth,
                                    borderColor = borderColor,
                                    onClick = { onCellClick(student.id, student.fullName, day) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceHeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    background: Color,
    borderColor: Color,
    align: TextAlign,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .border(1.dp, borderColor)
            .background(background)
            .padding(horizontal = 6.dp),
        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = align,
            color = palette.onPaper,
        )
    }
}

@Composable
private fun AttendanceNameCell(name: String, width: androidx.compose.ui.unit.Dp, borderColor: Color) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(44.dp)
            .border(1.dp, borderColor)
            .background(palette.paperBackground)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(name, fontSize = 12.sp, color = palette.onPaper)
    }
}

@Composable
private fun AttendanceDayDialog(
    studentName: String,
    dateLabel: String,
    lessons: List<AttendanceLessonRow>,
    onDismiss: () -> Unit,
) {
    val missedCount = lessons.count { !it.present }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Посещаемость за день") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("$studentName · $dateLabel", fontWeight = FontWeight.Medium)
                if (lessons.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("—", fontSize = 28.sp, color = Color(0xFFC5CED8))
                    }
                    Text(
                        "В расписании нет занятий в этот день недели.",
                        color = Color(0xFF8A97A8),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        if (missedCount == 0) "Пропусков нет"
                        else "Пропущено уроков: $missedCount",
                        color = if (missedCount > 0) Color(0xFFE25555) else Color(0xFF5B6B82),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    lessons.forEach { lesson ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Text(
                                "${lesson.lessonNumber} пара · ${lesson.subjectName}",
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                            Text(
                                "${lesson.timeLabel} · ${lesson.teacherName}",
                                color = Color(0xFF8A97A8),
                                fontSize = 12.sp,
                            )
                            if (!lesson.present) {
                                Text(
                                    if (lesson.absenceReason != null) "Пропуск (журнал: ${lesson.absenceReason})"
                                    else "Пропуск",
                                    color = Color(0xFFE25555),
                                    fontSize = 12.sp,
                                )
                            } else {
                                Text("В журнале: —", color = Color(0xFF8A97A8), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

@Composable
private fun AttendanceDayCell(
    missedCount: Int?,
    width: androidx.compose.ui.unit.Dp,
    borderColor: Color,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(width)
            .height(44.dp)
            .border(1.dp, borderColor)
            .background(palette.paperBackground)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (missedCount) {
            null -> Text(
                "—",
                fontSize = 16.sp,
                color = palette.onPaperMuted,
                fontWeight = FontWeight.Medium,
            )
            0 -> Unit
            else -> Text(
                missedCount.toString(),
                fontSize = 14.sp,
                color = palette.accentRed,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
