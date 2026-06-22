package com.example.s_app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Платформенные настройки UI: Android — отдельный мобильный shell, Desktop — классический. */
expect object PlatformUiConfig {
    val useDedicatedMobileUi: Boolean
    val elementScale: Float
    val mobileContentPadding: Dp
    val mobileSidebarWidth: Dp
}

val LocalPlatformUiScale = staticCompositionLocalOf { 1f }

@Composable
fun scaledSp(base: Float): Float = base * LocalPlatformUiScale.current

@Composable
fun scaledDp(base: Dp): Dp = (base.value * LocalPlatformUiScale.current).dp
