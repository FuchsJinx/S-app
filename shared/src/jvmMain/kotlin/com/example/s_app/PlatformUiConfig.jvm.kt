package com.example.s_app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

actual object PlatformUiConfig {
    actual val useDedicatedMobileUi: Boolean = false
    actual val elementScale: Float = 1f
    actual val mobileContentPadding: Dp = 12.dp
    actual val mobileSidebarWidth: Dp = 260.dp
}
