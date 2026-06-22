package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ReportTable
import kotlin.math.round

@Composable
fun HomeScreen(homeSql: HomeSqlService, refreshKey: Int = 0) {
    val palette = LocalAppPalette.current
    val today = remember { todayIsoDate() }
    val dashboard = remember(refreshKey) { homeSql.loadDashboard() }
    val dateTitle = remember(today) { formatDashboardDateLong(today) }
    val compact = LocalWindowSizeClass.current.isCompact()
    val medium = LocalWindowSizeClass.current == WindowSizeClass.Medium
    var search by remember { mutableStateOf("") }
    var exportFeedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    val filteredEvents = remember(dashboard.recentEvents, search) {
        if (search.isBlank()) dashboard.recentEvents
        else dashboard.recentEvents.filter { it.text.contains(search, ignoreCase = true) }
    }
    val filteredUpcoming = remember(dashboard.upcomingEvents, search) {
        if (search.isBlank()) dashboard.upcomingEvents
        else dashboard.upcomingEvents.filter { "${it.title} ${it.dateLabel}".contains(search, ignoreCase = true) }
    }
    val chartBars = remember(dashboard.subjectGrades) {
        dashboard.subjectGrades.map { bar ->
            InteractiveChartBar(
                id = bar.subjectName,
                label = bar.label,
                value = bar.average,
                displayValue = formatChartAxis(bar.average),
                detail = "${bar.subjectName}: средний балл ${formatChartAxis(bar.average)}",
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(bottom = 64.dp),
        ) {
            item {
                HomeDashboardHeader(
                    dateTitle = dateTitle,
                    schoolLabel = dashboard.schoolLabel,
                    academicYear = dashboard.academicYearLabel,
                    compact = compact,
                )
            }
            item {
                ScreenSearchExportRow(
                    search = search,
                    onSearchChange = { search = it },
                    searchPlaceholder = "Поиск по событиям и занятиям...",
                    onExport = {
                        exportFeedback = exportFeedbackFromResult(
                            exportTableToExcel(
                                ReportTable(
                                    title = "Главная · ${dashboard.schoolLabel}",
                                    subtitle = dashboard.academicYearLabel,
                                    headers = listOf("Показатель", "Значение", "Комментарий"),
                                    rows = dashboard.stats.map { listOf(it.title, it.value, it.subtitle) },
                                ),
                                "Главная_${todayIsoDate().replace("-", "")}",
                            ),
                        )
                    },
                )
            }
            item { HomeStatsRow(stats = dashboard.stats, compact = compact, medium = medium) }
            if (compact) {
                item {
                    InteractiveBarChartCard(
                        title = "Средний балл по предметам",
                        subtitle = "Нажмите на столбец для деталей",
                        bars = chartBars,
                        barColor = palette.chartBar,
                        emptyMessage = "Нет оценок для построения графика",
                    )
                }
                item { HomeRecentEventsCard(events = filteredEvents) }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        InteractiveBarChartCard(
                            title = "Средний балл по предметам",
                            subtitle = "Нажмите на столбец для деталей",
                            bars = chartBars,
                            barColor = palette.chartBar,
                            emptyMessage = "Нет оценок для построения графика",
                            modifier = Modifier.weight(1.2f),
                        )
                        HomeRecentEventsCard(
                            events = filteredEvents,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                }
            }
            item { HomeUpcomingEventsSection(events = filteredUpcoming) }
        }

        AppFeedbackDialog(feedback = exportFeedback, onDismiss = { exportFeedback = null })
    }
}

@Composable
private fun HomeDashboardHeader(
    dateTitle: String,
    schoolLabel: String,
    academicYear: String,
    compact: Boolean,
) {
    val palette = LocalAppPalette.current
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Панель управления",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Text(
                "$dateTitle · $schoolLabel",
                color = palette.textMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Учебный год: $academicYear",
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Панель управления",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                Text(
                    "$dateTitle · $schoolLabel",
                    color = palette.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                "Учебный год: $academicYear",
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun HomeStatsRow(
    stats: List<HomeStatItem>,
    compact: Boolean,
    medium: Boolean,
) {
    if (stats.isEmpty()) return
    when {
        compact -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    stats.take(2).forEach { HomeStatCardView(it, Modifier.weight(1f)) }
                }
                if (stats.size > 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        stats.drop(2).take(2).forEach { HomeStatCardView(it, Modifier.weight(1f)) }
                    }
                }
            }
        }
        medium -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                stats.forEach { HomeStatCardView(it, Modifier.width(200.dp)) }
            }
        }
        else -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                stats.forEach { HomeStatCardView(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun HomeStatCardView(data: HomeStatItem, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(data.title, color = palette.textMuted, fontSize = 13.sp)
            Text(
                data.value,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Text(data.subtitle, color = palette.textMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun HomeRecentEventsCard(
    events: List<HomeActivityEvent>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Последние события", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            if (events.isEmpty()) {
                Text("Событий пока нет", color = palette.textMuted, fontSize = 13.sp)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    items(events.size) { index ->
                        val event = events[index]
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.divider),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(eventDotColor(event.kind, palette)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(event.text, fontSize = 13.sp, color = palette.textSecondary)
                                Text(event.timeLabel, fontSize = 11.sp, color = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeUpcomingEventsSection(events: List<HomeUpcomingItem>) {
    val palette = LocalAppPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Ближайшие события", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            Text("📅", fontSize = 16.sp)
        }
        if (events.isEmpty()) {
            Text("Нет запланированных событий", color = palette.textMuted, fontSize = 13.sp)
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                events.forEach { event ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                event.dateLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                            )
                            Text(
                                event.title,
                                fontSize = 13.sp,
                                color = palette.textSecondary,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun eventDotColor(kind: HomeEventKind, palette: AppPalette): Color = when (kind) {
    HomeEventKind.Grade -> palette.accentGreen
    HomeEventKind.Absence -> palette.accentOrange
    HomeEventKind.Homework -> palette.primary
}

private fun formatChartAxis(value: Double): String =
    (round(value * 10.0) / 10.0).toString()

private val weekdayTitlesRu = listOf(
    "Понедельник",
    "Вторник",
    "Среда",
    "Четверг",
    "Пятница",
    "Суббота",
    "Воскресенье",
)

private fun formatDashboardDateLong(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val weekday = weekdayTitlesRu.getOrElse(isoWeekdayMonFirst(isoDate) - 1) { "" }
    val day = parts[2].trimStart('0').ifEmpty { "0" }
    val month = monthNamesRuForDashboard.getOrNull(parts[1].toInt() - 1) ?: parts[1]
    val year = parts[0]
    return "$weekday, $day $month $year"
}

private val monthNamesRuForDashboard = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)
