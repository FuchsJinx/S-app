package com.example.s_app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
fun SyncLoadingOverlay(
    visible: Boolean,
    message: String = "Синхронизация данных…",
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scale = if (PlatformUiConfig.useDedicatedMobileUi) PlatformUiConfig.elementScale else 1f
    val transition = rememberInfiniteTransition(label = "syncOverlay")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
        ),
        label = "syncRotation",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "syncPulse",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(100f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f)),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalPlatformUiScale provides scale) {
                Surface(
                    shape = RoundedCornerShape(scaledDp(18.dp)),
                    color = palette.surface,
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = scaledDp(28.dp),
                            vertical = scaledDp(22.dp),
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(scaledDp(12.dp)),
                    ) {
                        Box(
                            modifier = Modifier.size(scaledDp(64.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(scaledDp(56.dp))
                                    .rotate(rotation),
                            ) {
                                val stroke = 4.dp.toPx()
                                val inset = stroke / 2f
                                drawArc(
                                    color = palette.primary.copy(alpha = 0.18f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = palette.primary,
                                    startAngle = -90f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                "⟳",
                                fontSize = scaledSp(20f).sp,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            message,
                            fontSize = scaledSp(14f).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                        Text(
                            "Обновляем данные с облаком",
                            fontSize = scaledSp(12f).sp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
        }
    }
}
