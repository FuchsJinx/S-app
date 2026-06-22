package com.example.s_app

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val title: String) {
    Light("Светлая"),
    Dark("Тёмная"),
}

data class AppPalette(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceCard: Color,
    val sidebar: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryMuted: Color,
    val primaryContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val divider: Color,
    val accentGreen: Color,
    val accentRed: Color,
    val accentOrange: Color,
    val chartBar: Color,
    val chartBarMuted: Color,
    val chartBarSelected: Color,
    val filterCard: Color,
    val detailCard: Color,
    val sidebarItemText: Color,
    val sidebarItemSelected: Color,
    val sidebarBadgeBg: Color,
    val sidebarBadgeText: Color,
    val profileHighlight: Color,
    val overlay: Color,
    val tableHeader: Color,
    val tableText: Color,
    val tableLink: Color,
    /** Светлые «бумажные» фоны (расписание, таблицы) — в тёмной теме остаются светлыми */
    val paperBackground: Color,
    val paperBackgroundAlt: Color,
    val paperHeaderBackground: Color,
    val onPaper: Color,
    val onPaperMuted: Color,
)

val LocalAppPalette = staticCompositionLocalOf { lightAppPalette }

private val lightAppPalette = AppPalette(
    background = Color(0xFFF3F6FB),
    surface = Color.White,
    surfaceMuted = Color(0xFFF8FBFF),
    surfaceCard = Color(0xFFF8FAFD),
    sidebar = Color(0xFFF8FAFE),
    primary = Color(0xFF2F80ED),
    onPrimary = Color.White,
    primaryMuted = Color(0xFF93B4F5),
    primaryContainer = Color(0xFFE8F1FF),
    textPrimary = Color(0xFF243447),
    textSecondary = Color(0xFF3D4F66),
    textMuted = Color(0xFF8A97A8),
    border = Color(0xFFE6EDF6),
    divider = Color(0xFFF0F2F5),
    accentGreen = Color(0xFF1F9D55),
    accentRed = Color(0xFFE25555),
    accentOrange = Color(0xFFF59E0B),
    chartBar = Color(0xFF2F6FED),
    chartBarMuted = Color(0xFF93B4F5),
    chartBarSelected = Color(0xFF1D5FD6),
    filterCard = Color(0xFFF4F8FC),
    detailCard = Color(0xFFFAFBFD),
    sidebarItemText = Color(0xFF5C6E86),
    sidebarItemSelected = Color(0xFF2F80ED),
    sidebarBadgeBg = Color(0xFFE9EFF8),
    sidebarBadgeText = Color(0xFF5A6F8A),
    profileHighlight = Color(0xFFE8F1FF),
    overlay = Color(0x66000000),
    tableHeader = Color(0xFF8A9AB1),
    tableText = Color(0xFF3C4F69),
    tableLink = Color(0xFF2F6FED),
    paperBackground = Color.White,
    paperBackgroundAlt = Color(0xFFFAFCFE),
    paperHeaderBackground = Color(0xFFE8F1FF),
    onPaper = Color(0xFF1E1E1E),
    onPaperMuted = Color(0xFF5B6B82),
)

private val darkAppPalette = AppPalette(
    background = Color(0xFF0B0F14),
    surface = Color(0xFF161B22),
    surfaceMuted = Color(0xFF1C2128),
    surfaceCard = Color(0xFF1A2030),
    sidebar = Color(0xFF0D1117),
    primary = Color(0xFF58A6FF),
    onPrimary = Color(0xFF0B0F14),
    primaryMuted = Color(0xFF388BFD),
    primaryContainer = Color(0xFF1C3A5C),
    textPrimary = Color(0xFFE6EDF3),
    textSecondary = Color(0xFFC9D1D9),
    textMuted = Color(0xFF8B949E),
    border = Color(0xFF30363D),
    divider = Color(0xFF21262D),
    accentGreen = Color(0xFF3FB950),
    accentRed = Color(0xFFFF7B72),
    accentOrange = Color(0xFFD29922),
    chartBar = Color(0xFF58A6FF),
    chartBarMuted = Color(0xFF388BFD),
    chartBarSelected = Color(0xFF79C0FF),
    filterCard = Color(0xFF1C2128),
    detailCard = Color(0xFF1A2030),
    sidebarItemText = Color(0xFF9BA7B4),
    sidebarItemSelected = Color(0xFF1F6FEB),
    sidebarBadgeBg = Color(0xFF30363D),
    sidebarBadgeText = Color(0xFFC9D1D9),
    profileHighlight = Color(0xFF1C3A5C),
    overlay = Color(0x99000000),
    tableHeader = Color(0xFF8B949E),
    tableText = Color(0xFFC9D1D9),
    tableLink = Color(0xFF58A6FF),
    paperBackground = Color.White,
    paperBackgroundAlt = Color(0xFFFAFCFE),
    paperHeaderBackground = Color(0xFFE8F1FF),
    onPaper = Color(0xFF1E1E1E),
    onPaperMuted = Color(0xFF5B6B82),
)

@Composable
fun AppTheme(
    mode: AppThemeMode,
    content: @Composable () -> Unit,
) {
    val palette = when (mode) {
        AppThemeMode.Light -> lightAppPalette
        AppThemeMode.Dark -> darkAppPalette
    }
    val colorScheme = when (mode) {
        AppThemeMode.Light -> lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.primary,
            surface = palette.surface,
            surfaceVariant = palette.surfaceMuted,
            background = palette.background,
            onSurface = palette.textPrimary,
            onBackground = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.accentRed,
        )
        AppThemeMode.Dark -> darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.primary,
            surface = palette.surface,
            surfaceVariant = palette.surfaceMuted,
            background = palette.background,
            onSurface = palette.textPrimary,
            onBackground = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.accentRed,
        )
    }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
