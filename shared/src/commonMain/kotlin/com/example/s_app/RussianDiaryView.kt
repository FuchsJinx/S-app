package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RussianDiaryJournalView(
    diary: StudentDiaryWeek,
    modifier: Modifier = Modifier,
    onHomeworkClick: ((StudentDiaryDay, StudentDiaryLessonSlot) -> Unit)? = null,
    onGradeClick: ((StudentDiaryDay, StudentDiaryLessonSlot) -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    val compact = PlatformUiConfig.useDedicatedMobileUi

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
        ) {
            if (compact) {
                diary.days.forEach { day ->
                    DiaryDayBlock(
                        day = day,
                        compact = true,
                        onHomeworkClick = onHomeworkClick,
                        onGradeClick = onGradeClick,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        diary.days.take(3).forEach { day ->
                            DiaryDayBlock(
                                day = day,
                                compact = false,
                                onHomeworkClick = onHomeworkClick,
                                onGradeClick = onGradeClick,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        diary.days.drop(3).forEach { day ->
                            DiaryDayBlock(
                                day = day,
                                compact = false,
                                onHomeworkClick = onHomeworkClick,
                                onGradeClick = onGradeClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryDayBlock(
    day: StudentDiaryDay,
    compact: Boolean,
    onHomeworkClick: ((StudentDiaryDay, StudentDiaryLessonSlot) -> Unit)?,
    onGradeClick: ((StudentDiaryDay, StudentDiaryLessonSlot) -> Unit)?,
) {
    val palette = LocalAppPalette.current
    val borderColor = palette.onPaper
    val headerBg = palette.paperHeaderBackground
    val rowHeight = if (compact) 28.dp else 32.dp
    val dayNameWidth = if (compact) 22.dp else 28.dp
    val numberWidth = if (compact) 22.dp else 28.dp
    val gradeWidth = if (compact) 34.dp else 42.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor)
            .background(palette.paperBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderColor)
                .background(headerBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                "${day.weekdayLabel} · ${day.dateLabel}",
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.onPaper,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .then(if (compact) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        ) {
            Box(
                modifier = Modifier
                    .width(dayNameWidth)
                    .fillMaxHeight()
                    .border(1.dp, borderColor)
                    .background(headerBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.weekdayLabel.take(2),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { rotationZ = -90f },
                    color = palette.onPaper,
                )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row {
                    DiaryHeaderCell("№", numberWidth, headerBg, borderColor, compact)
                    DiaryHeaderCell("ПРЕДМЕТ", if (compact) 72.dp else 96.dp, headerBg, borderColor, compact)
                    DiaryHeaderCell("ДОМАШНЕЕ ЗАДАНИЕ", if (compact) 120.dp else 180.dp, headerBg, borderColor, compact)
                    DiaryHeaderCell("Оценка", gradeWidth, headerBg, borderColor, compact)
                }
                day.lessons.forEachIndexed { index, lesson ->
                    val stripe = if (index % 2 == 0) palette.paperBackground else palette.paperBackgroundAlt
                    Row {
                        DiaryBodyCell(
                            text = lesson.lessonNumber.toString(),
                            width = numberWidth,
                            height = rowHeight,
                            background = stripe,
                            borderColor = borderColor,
                            compact = compact,
                            align = TextAlign.Center,
                        )
                        DiaryBodyCell(
                            text = lesson.subjectName,
                            width = if (compact) 72.dp else 96.dp,
                            height = rowHeight,
                            background = stripe,
                            borderColor = borderColor,
                            compact = compact,
                        )
                        DiaryBodyCell(
                            text = lesson.homework,
                            width = if (compact) 120.dp else 180.dp,
                            height = rowHeight,
                            background = stripe,
                            borderColor = borderColor,
                            compact = compact,
                            highlight = lesson.homework.isNotBlank(),
                            onClick = if (lesson.homework.isNotBlank() && onHomeworkClick != null) {
                                { onHomeworkClick(day, lesson) }
                            } else {
                                null
                            },
                        )
                        DiaryBodyCell(
                            text = lesson.gradeDisplay,
                            width = gradeWidth,
                            height = rowHeight,
                            background = stripe,
                            borderColor = borderColor,
                            compact = compact,
                            align = TextAlign.Center,
                            highlight = lesson.gradeDisplay.isNotBlank(),
                            onClick = if (lesson.gradeDisplay.isNotBlank() && onGradeClick != null) {
                                { onGradeClick(day, lesson) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryHeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    background: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    compact: Boolean,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(if (compact) 26.dp else 30.dp)
            .border(1.dp, borderColor)
            .background(background)
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = if (compact) 7.sp else 8.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = if (compact) 8.sp else 9.sp,
            color = palette.onPaper,
        )
    }
}

@Composable
private fun DiaryBodyCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    background: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    compact: Boolean,
    align: TextAlign = TextAlign.Start,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .border(1.dp, borderColor)
            .background(background)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.TopStart,
    ) {
        Text(
            text = text.ifBlank { " " },
            fontSize = if (compact) 8.sp else 9.sp,
            lineHeight = if (compact) 9.sp else 10.sp,
            textAlign = align,
            maxLines = if (compact) 2 else 3,
            overflow = TextOverflow.Ellipsis,
            color = when {
                onClick != null && highlight -> Color(0xFF2F6FED)
                else -> palette.onPaper
            },
            fontWeight = if (onClick != null && highlight) FontWeight.Medium else FontWeight.Normal,
        )
    }
}
