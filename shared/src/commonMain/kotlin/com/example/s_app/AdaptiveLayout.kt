package com.example.s_app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowSizeClass {
    Compact,
    Medium,
    Expanded,
}

val LocalWindowSizeClass = compositionLocalOf { WindowSizeClass.Expanded }

fun windowSizeClassFromWidth(width: Dp): WindowSizeClass = when {
    width < 840.dp -> WindowSizeClass.Compact
    width < 1200.dp -> WindowSizeClass.Medium
    else -> WindowSizeClass.Expanded
}

fun WindowSizeClass.isCompact(): Boolean = this == WindowSizeClass.Compact

fun WindowSizeClass.contentPadding(): Dp = when {
    PlatformUiConfig.useDedicatedMobileUi -> PlatformUiConfig.mobileContentPadding
    this == WindowSizeClass.Compact -> 12.dp
    this == WindowSizeClass.Medium -> 18.dp
    else -> 24.dp
}

fun WindowSizeClass.sidebarWidth(): Dp = when {
    PlatformUiConfig.useDedicatedMobileUi -> PlatformUiConfig.mobileSidebarWidth
    this == WindowSizeClass.Compact -> 260.dp
    this == WindowSizeClass.Medium -> 210.dp
    else -> 230.dp
}

@Composable
fun ProvideWindowSizeClass(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val sizeClass = windowSizeClassFromWidth(maxWidth)
        CompositionLocalProvider(LocalWindowSizeClass provides sizeClass) {
            content()
        }
    }
}

@Composable
fun AdaptiveHeaderRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    if (compact) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            leading()
            trailing()
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).widthIn(min = 180.dp)) { leading() }
            trailing()
        }
    }
}

@Composable
fun AdaptiveHorizontalRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        content()
    }
}

@Composable
fun ScrollableTableContainer(
    modifier: Modifier = Modifier,
    minWidth: Dp = 720.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(modifier = Modifier.widthIn(min = minWidth)) {
            content()
        }
    }
}

@Composable
fun ScreenScrollColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
fun ScrollableDialogContent(
    modifier: Modifier = Modifier,
    maxHeight: Dp = 420.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
