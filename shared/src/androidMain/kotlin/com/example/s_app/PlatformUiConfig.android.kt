package com.example.s_app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

actual object PlatformUiConfig {
    actual val useDedicatedMobileUi: Boolean = true
    actual val elementScale: Float = 0.88f
    actual val mobileContentPadding: Dp = 8.dp
    actual val mobileSidebarWidth: Dp = 248.dp
}
