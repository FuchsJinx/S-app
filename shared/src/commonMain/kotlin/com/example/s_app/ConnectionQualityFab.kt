package com.example.s_app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.s_app.sync.ConnectionQuality

private val StatusPanelBackground = Color(0xFF1A2332)
private val StatusTextPrimary = Color(0xFFFFFFFF)
private val StatusTextSecondary = Color(0xB3FFFFFF)

@Composable
fun ConnectionQualityFab(
    quality: ConnectionQuality,
    isSyncing: Boolean,
    pendingOperations: Int,
    modifier: Modifier = Modifier,
) {
    if (PlatformUiConfig.useDedicatedMobileUi) {
        MobileConnectionChip(
            quality = quality,
            isSyncing = isSyncing,
            pendingOperations = pendingOperations,
            modifier = modifier,
        )
    } else {
        DesktopConnectionFab(
            quality = quality,
            isSyncing = isSyncing,
            pendingOperations = pendingOperations,
            modifier = modifier,
        )
    }
}

@Composable
private fun MobileConnectionChip(
    quality: ConnectionQuality,
    isSyncing: Boolean,
    pendingOperations: Int,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "mobileConnPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isSyncing) 1.04f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mobileConnScale",
    )
    val accent = if (quality == ConnectionQuality.Offline) Color(0xFFE25555) else Color(0xFF2F80ED)

    Box(modifier = modifier.zIndex(20f)) {
        if (expanded) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 52.dp)
                    .widthIn(min = 200.dp, max = 280.dp),
                shape = RoundedCornerShape(12.dp),
                color = StatusPanelBackground,
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Соединение: ${quality.label}",
                        fontSize = scaledSp(13f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusTextPrimary,
                    )
                    if (pendingOperations > 0) {
                        Text(
                            "Ожидает синхронизации: $pendingOperations",
                            fontSize = scaledSp(12f).sp,
                            color = StatusTextSecondary,
                        )
                    }
                    if (isSyncing) {
                        Text(
                            "Идёт синхронизация…",
                            fontSize = scaledSp(12f).sp,
                            color = Color(0xFF93C5FD),
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .scale(if (isSyncing) scale else 1f)
                .clickable { expanded = !expanded },
            shape = RoundedCornerShape(20.dp),
            color = StatusPanelBackground,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(scaledDp(28.dp))
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    SignalBars(
                        quality = quality,
                        barColor = Color.White,
                        inactiveAlpha = 0.35f,
                        compact = true,
                    )
                }
                Column {
                    Text(
                        "Сеть",
                        fontSize = scaledSp(10f).sp,
                        color = StatusTextSecondary,
                    )
                    Text(
                        quality.label,
                        fontSize = scaledSp(13f).sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusTextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopConnectionFab(
    quality: ConnectionQuality,
    isSyncing: Boolean,
    pendingOperations: Int,
    modifier: Modifier = Modifier,
) {
    var showHint by remember { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "fabPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isSyncing) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fabScale",
    )

    Box(modifier = modifier.zIndex(20f)) {
        if (showHint) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 52.dp, end = 4.dp)
                    .widthIn(min = 220.dp, max = 320.dp),
                shape = RoundedCornerShape(12.dp),
                color = StatusPanelBackground,
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Соединение: ${quality.label}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusTextPrimary,
                    )
                    if (pendingOperations > 0) {
                        Text(
                            "Ожидает синхронизации: $pendingOperations",
                            fontSize = 13.sp,
                            color = StatusTextSecondary,
                        )
                    }
                    if (isSyncing) {
                        Text(
                            "Идёт синхронизация…",
                            fontSize = 13.sp,
                            color = Color(0xFF93C5FD),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .scale(if (isSyncing) scale else 1f)
                .size(40.dp)
                .clip(CircleShape)
                .background(if (quality == ConnectionQuality.Offline) Color(0xFFE25555) else Color(0xFF2F80ED))
                .clickable { showHint = !showHint },
            contentAlignment = Alignment.Center,
        ) {
            SignalBars(
                quality = quality,
                barColor = Color.White,
                inactiveAlpha = 0.28f,
                compact = false,
            )
        }
    }
}

@Composable
private fun SignalBars(
    quality: ConnectionQuality,
    barColor: Color,
    inactiveAlpha: Float,
    compact: Boolean,
) {
    val heights = if (compact) listOf(5, 7, 9, 11) else listOf(6, 9, 12, 15)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEachIndexed { index, heightDp ->
            val active = index < quality.activeBars
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = scaledDp(heightDp.dp))
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        barColor.copy(alpha = if (active) 1f else inactiveAlpha),
                    ),
            )
        }
    }
}
