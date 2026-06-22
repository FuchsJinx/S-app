package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class InteractiveChartBar(
    val id: String,
    val label: String,
    val value: Double,
    val displayValue: String,
    val detail: String? = null,
)

@Composable
fun InteractiveBarChartCard(
    title: String,
    subtitle: String? = null,
    bars: List<InteractiveChartBar>,
    modifier: Modifier = Modifier,
    barColor: Color = LocalAppPalette.current.chartBar,
    emptyMessage: String = "Нет данных для построения графика",
) {
    val palette = LocalAppPalette.current
    var selectedId by remember(bars) { mutableStateOf<String?>(null) }
    val selectedBar = bars.firstOrNull { it.id == selectedId }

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
                subtitle?.let {
                    Text(it, fontSize = 12.sp, color = palette.textMuted)
                }
            }
            if (bars.isEmpty()) {
                Text(emptyMessage, color = palette.textMuted, fontSize = 13.sp)
            } else {
                InteractiveBarChart(
                    bars = bars,
                    selectedId = selectedId,
                    onBarSelected = { id -> selectedId = if (selectedId == id) null else id },
                    barColor = barColor,
                )
                selectedBar?.let { bar ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.filterCard)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            bar.detail ?: "${bar.label}: ${bar.displayValue}",
                            fontSize = 13.sp,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                } ?: Text(
                    "Нажмите на столбец для деталей",
                    fontSize = 12.sp,
                    color = palette.textMuted,
                )
            }
        }
    }
}

@Composable
fun InteractiveBarChart(
    bars: List<InteractiveChartBar>,
    selectedId: String?,
    onBarSelected: (String) -> Unit,
    barColor: Color,
    modifier: Modifier = Modifier,
    minValue: Double? = null,
    maxValue: Double? = null,
) {
    val palette = LocalAppPalette.current
    val computedMin = minValue ?: bars.minOfOrNull { it.value }?.coerceAtMost(0.0) ?: 0.0
    val computedMax = maxValue ?: bars.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val span = (computedMax - computedMin).coerceAtLeast(0.01)
    val maxBarHeight = 160.dp

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(computedMax, (computedMax + computedMin) / 2, computedMin).forEach { tick ->
                Text(
                    formatChartTick(tick),
                    fontSize = 10.sp,
                    color = palette.textMuted,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { bar ->
                val selected = bar.id == selectedId
                val normalized = ((bar.value - computedMin) / span).toFloat().coerceIn(0f, 1f)
                val barHeight = maxBarHeight * normalized
                Column(
                    modifier = Modifier
                        .widthIn(min = 36.dp, max = 72.dp)
                        .weight(1f)
                        .clickable { onBarSelected(bar.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        if (selected) bar.displayValue else "",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) palette.primary else Color.Transparent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.height(16.dp),
                    )
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(barHeight.coerceAtLeast(if (selected) 8.dp else 4.dp))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                when {
                                    selected -> palette.chartBarSelected
                                    selectedId != null -> palette.chartBarMuted
                                    else -> barColor
                                },
                            ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        bar.label,
                        fontSize = 10.sp,
                        color = if (selected) palette.primary else palette.textMuted,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun formatChartTick(value: Double): String {
    val rounded = (kotlin.math.round(value * 10.0) / 10.0)
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}
