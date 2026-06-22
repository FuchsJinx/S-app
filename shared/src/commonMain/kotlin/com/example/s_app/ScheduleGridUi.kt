package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val scheduleDayNames = mapOf(
    1 to "Понедельник",
    2 to "Вторник",
    3 to "Среда",
    4 to "Четверг",
    5 to "Пятница",
    6 to "Суббота",
)

data class ScheduleCellClick(
    val weekday: Int,
    val lessonNumber: Int,
    val groupName: String,
    val studyGroupId: Long,
    val weekParity: WeekParityMode,
    val existing: ScheduleLessonCell?,
)

@Composable
fun ScheduleGridCard(
    grid: ScheduleGridData,
    searchQuery: String = "",
    highlightParity: WeekParityMode? = null,
    interactive: Boolean = false,
    onCellClick: (ScheduleCellClick) -> Unit = {},
    onTimeClick: (lessonNumber: Int, timeLabel: String) -> Unit = { _, _ -> },
) {
    val palette = LocalAppPalette.current
    val rowHeight = 80.dp
    val borderColor = palette.onPaper
    val headerBg = palette.paperHeaderBackground
    val q = searchQuery.trim()
    val filteredRows = remember(grid, q) {
        if (q.isBlank()) grid.rowsByDay
        else grid.rowsByDay.mapValues { (_, rows) ->
            rows.filter { row ->
                scheduleDayNames[row.weekday]?.contains(q, ignoreCase = true) == true ||
                    row.timeLabel.contains(q, ignoreCase = true) ||
                    row.cellsByGroup.values.any { it.matchesSearch(q) }
            }
        }.filterValues { it.isNotEmpty() }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(8.dp),
        ) {
            Column {
                Row {
                    ScheduleGridHeaderCell("День", 52.dp, headerBg, borderColor)
                    ScheduleGridHeaderCell("Пара", 48.dp, headerBg, borderColor)
                    ScheduleGridHeaderCell("Время", 100.dp, headerBg, borderColor)
                    grid.groupColumns.forEach { group ->
                        ScheduleGridHeaderCell(group, 170.dp, headerBg, borderColor)
                    }
                }

                filteredRows.toSortedMap().forEach { (weekday, dayRows) ->
                    val dayBlockHeight = rowHeight * dayRows.size
                    Row(verticalAlignment = Alignment.Top) {
                        ScheduleGridDayCell(
                            dayName = scheduleDayNames[weekday] ?: "День $weekday",
                            height = dayBlockHeight,
                            borderColor = borderColor,
                        )
                        Column {
                            dayRows.forEachIndexed { index, row ->
                                val stripe = if (index % 2 == 0) palette.paperBackground else palette.paperBackgroundAlt
                                Row {
                                    ScheduleGridTextCell(
                                        text = row.lessonNumber.toString(),
                                        width = 48.dp,
                                        height = rowHeight,
                                        align = TextAlign.Center,
                                        borderColor = borderColor,
                                        background = stripe,
                                    )
                                    ScheduleGridTextCell(
                                        text = row.timeLabel,
                                        width = 100.dp,
                                        height = rowHeight,
                                        align = TextAlign.Center,
                                        fontSize = 11.sp,
                                        borderColor = borderColor,
                                        background = stripe,
                                        onClick = if (interactive) {
                                            { onTimeClick(row.lessonNumber, row.timeLabel) }
                                        } else {
                                            null
                                        },
                                    )
                                    grid.groupColumns.forEach { group ->
                                        val studyGroupId = grid.groupIds[group] ?: 0L
                                        ScheduleSplitCellContent(
                                            cell = row.cellsByGroup[group] ?: ScheduleSplitCell(),
                                            width = 170.dp,
                                            height = rowHeight,
                                            borderColor = borderColor,
                                            background = stripe,
                                            highlightParity = highlightParity,
                                            interactive = interactive,
                                            onClick = { parity, existing ->
                                                onCellClick(
                                                    ScheduleCellClick(
                                                        weekday = row.weekday,
                                                        lessonNumber = row.lessonNumber,
                                                        groupName = group,
                                                        studyGroupId = studyGroupId,
                                                        weekParity = parity,
                                                        existing = existing,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleGridDayCell(dayName: String, height: Dp, borderColor: Color) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(52.dp)
            .height(height)
            .border(1.dp, borderColor)
            .background(palette.paperHeaderBackground),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = dayName,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            color = palette.onPaper,
            modifier = Modifier.graphicsLayer { rotationZ = -90f },
        )
    }
}

@Composable
private fun ScheduleSplitCellContent(
    cell: ScheduleSplitCell,
    width: Dp,
    height: Dp,
    borderColor: Color,
    background: Color,
    highlightParity: WeekParityMode?,
    interactive: Boolean,
    onClick: (WeekParityMode, ScheduleLessonCell?) -> Unit,
) {
    val isEmpty = cell.everyWeek == null && cell.numerator == null && cell.denominator == null

    if (isEmpty) {
        ScheduleLessonHalf(
            lesson = null,
            modifier = Modifier
                .width(width)
                .height(height)
                .border(1.dp, borderColor)
                .background(background)
                .then(
                    if (interactive) Modifier.clickable { onClick(WeekParityMode.Every, null) }
                    else Modifier,
                ),
            placeholder = if (interactive) "+" else "",
        )
        return
    }

    if (cell.everyWeek != null) {
        ScheduleLessonHalf(
            lesson = cell.everyWeek,
            modifier = Modifier
                .width(width)
                .height(height)
                .border(1.dp, borderColor)
                .background(background)
                .then(if (interactive) Modifier.clickable { onClick(WeekParityMode.Every, cell.everyWeek) } else Modifier),
            dimmed = highlightParity != null && highlightParity != WeekParityMode.Every,
        )
        return
    }

    Column(
        modifier = Modifier
            .width(width)
            .height(height)
            .border(1.dp, borderColor)
            .background(background),
    ) {
        ScheduleLessonHalf(
            lesson = cell.numerator,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(0.5.dp, borderColor)
                .background(
                    if (highlightParity == WeekParityMode.Denominator && cell.numerator != null) {
                        background.copy(alpha = 0.45f)
                    } else {
                        background
                    },
                )
                .then(
                    if (interactive) {
                        Modifier.clickable { onClick(WeekParityMode.Numerator, cell.numerator) }
                    } else {
                        Modifier
                    },
                ),
            dimmed = highlightParity == WeekParityMode.Denominator,
            placeholder = if (interactive && cell.numerator == null) "+" else "",
        )
        ScheduleLessonHalf(
            lesson = cell.denominator,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(
                    if (highlightParity == WeekParityMode.Numerator && cell.denominator != null) {
                        background.copy(alpha = 0.45f)
                    } else {
                        background
                    },
                )
                .then(
                    if (interactive) {
                        Modifier.clickable { onClick(WeekParityMode.Denominator, cell.denominator) }
                    } else {
                        Modifier
                    },
                ),
            dimmed = highlightParity == WeekParityMode.Numerator,
            placeholder = if (interactive && cell.denominator == null) "+" else "",
        )
    }
}

@Composable
private fun ScheduleLessonHalf(
    lesson: ScheduleLessonCell?,
    modifier: Modifier,
    dimmed: Boolean = false,
    placeholder: String = "",
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (lesson == null) {
            if (placeholder.isNotBlank()) {
                Text(
                    placeholder,
                    fontSize = 14.sp,
                    color = palette.onPaperMuted.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                Text(
                    text = "${lesson.subjectName} ${lesson.teacherSurname}".trim(),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (dimmed) palette.onPaperMuted else palette.onPaper,
                )
                Text(
                    text = if (lesson.denominatorStyle) {
                        "${lesson.teacherSurname} ${lesson.roomNumber}".trim()
                    } else {
                        lesson.roomNumber
                    },
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (dimmed) palette.onPaperMuted else palette.onPaperMuted,
                )
            }
        }
    }
}

@Composable
private fun ScheduleGridHeaderCell(text: String, width: Dp, background: Color, borderColor: Color) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(44.dp)
            .border(1.dp, borderColor)
            .background(background)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
            color = palette.onPaper,
        )
    }
}

@Composable
private fun ScheduleGridTextCell(
    text: String,
    width: Dp,
    height: Dp,
    borderColor: Color,
    background: Color = Color.White,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
    lineHeight: androidx.compose.ui.unit.TextUnit = 14.sp,
    align: TextAlign = TextAlign.Start,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .border(1.dp, borderColor)
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.TopStart,
    ) {
        Text(
            text = text.ifBlank { " " },
            fontSize = fontSize,
            lineHeight = lineHeight,
            textAlign = align,
            color = palette.onPaper,
        )
    }
}

@Composable
fun WeeklyScheduleGridCard(
    schedule: WeeklyScheduleData,
    searchQuery: String = "",
    highlightParity: WeekParityMode? = schedule.highlightParity,
) {
    val palette = LocalAppPalette.current
    val rowHeight = 80.dp
    val dayColumnWidth = 140.dp
    val timeColumnWidth = 100.dp
    val borderColor = palette.onPaper
    val headerBg = palette.paperHeaderBackground
    val q = searchQuery.trim()
    val filteredTimeRows = remember(schedule, q) {
        if (q.isBlank()) schedule.timeRows
        else schedule.timeRows.filter { row ->
            row.timeLabel.contains(q, ignoreCase = true) ||
                schedule.weekdays.any { weekday ->
                    schedule.cells[weekday to row.lessonNumber]?.matchesSearch(q) == true
                }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(8.dp),
        ) {
            Column {
                Row {
                    ScheduleGridHeaderCell("Время", timeColumnWidth, headerBg, borderColor)
                    schedule.weekdays.forEach { weekday ->
                        ScheduleGridHeaderCell(
                            scheduleDayNames[weekday] ?: "День $weekday",
                            dayColumnWidth,
                            headerBg,
                            borderColor,
                        )
                    }
                }
                filteredTimeRows.forEachIndexed { index, row ->
                    val stripe = if (index % 2 == 0) palette.paperBackground else palette.paperBackgroundAlt
                    Row {
                        ScheduleGridTextCell(
                            text = row.timeLabel,
                            width = timeColumnWidth,
                            height = rowHeight,
                            align = TextAlign.Center,
                            borderColor = borderColor,
                            background = stripe,
                            fontSize = 11.sp,
                        )
                        schedule.weekdays.forEach { weekday ->
                            ScheduleSplitCellContent(
                                cell = schedule.cells[weekday to row.lessonNumber] ?: ScheduleSplitCell(),
                                width = dayColumnWidth,
                                height = rowHeight,
                                borderColor = borderColor,
                                background = stripe,
                                highlightParity = highlightParity,
                                interactive = false,
                                onClick = { _, _ -> },
                            )
                        }
                    }
                }
            }
        }
    }
}

fun ScheduleSplitCell.matchesSearch(query: String): Boolean {
    fun ScheduleLessonCell?.matches(): Boolean =
        this?.let {
            "$subjectName $teacherName $teacherSurname $roomNumber".contains(query, ignoreCase = true)
        } == true
    return everyWeek.matches() || numerator.matches() || denominator.matches()
}

fun ScheduleSplitCell.formatForExport(): String {
    everyWeek?.let { lesson ->
        return "${lesson.subjectName}; ${lesson.teacherName}; ${lesson.roomNumber}"
    }
    val top = numerator?.let { "${it.subjectName}; ${it.teacherSurname}; ${it.roomNumber}" }
    val bottom = denominator?.let { "${it.subjectName}; ${it.teacherSurname}; ${it.roomNumber}" }
    return listOfNotNull(top, bottom).joinToString(" / ").ifBlank { "—" }
}
