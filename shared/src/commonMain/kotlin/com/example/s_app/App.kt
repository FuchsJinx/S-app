package com.example.s_app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.s_app.sync.ConnectionMonitor
import com.example.s_app.sync.ConnectionQuality
import com.example.s_app.sync.SyncStatus
import com.example.s_app.sync.syncResultToFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@Preview
fun App() {
    val schoolApp = remember { SchoolApp.createDemo() }
    var session by remember { mutableStateOf<Session?>(null) }
    var selectedModule by remember { mutableStateOf(ModuleKey.Home) }
    var refreshKey by remember { mutableStateOf(0) }
    var syncStatus by remember { mutableStateOf(schoolApp.sync.status()) }
    var syncFeedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    var themeMode by remember { mutableStateOf(AppThemeMode.Light) }
    var connectionQuality by remember { mutableStateOf(ConnectionQuality.Good) }
    var isSyncing by remember { mutableStateOf(false) }
    var appReady by remember { mutableStateOf(false) }
    val syncScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        ConnectionMonitor.observe { quality ->
            connectionQuality = quality
            schoolApp.sync.setOnline(quality != ConnectionQuality.Offline)
            syncStatus = schoolApp.sync.status()
        }
    }

    LaunchedEffect(Unit) {
        isSyncing = true
        val result = withContext(Dispatchers.Default) {
            schoolApp.sync.synchronizeDetailed(incrementalOnly = false)
        }
        if (!result.remoteApplied) {
            schoolApp.sync.ensureLocalSeedIfEmpty()
        }
        syncStatus = schoolApp.sync.status()
        if (result.remoteApplied) refreshKey += 1
        isSyncing = false
        appReady = true
    }

    fun runSync(incrementalOnly: Boolean = false, onFinished: (() -> Unit)? = null) {
        if (isSyncing) return
        syncScope.launch {
            isSyncing = true
            val result = withContext(Dispatchers.Default) {
                schoolApp.sync.synchronizeDetailed(incrementalOnly = incrementalOnly)
            }
            syncStatus = schoolApp.sync.status()
            if (!result.success && result.errors.isNotEmpty() && !result.usedLocalFallback) {
                syncFeedback = syncResultToFeedback(result)
            }
            if (result.remoteApplied || result.usedLocalFallback) refreshKey += 1
            isSyncing = false
            onFinished?.invoke()
        }
    }

    fun navigateToModule(module: ModuleKey) {
        if (module == selectedModule) return
        runSync(incrementalOnly = false) { selectedModule = module }
    }

    AppTheme(mode = themeMode) {
        ProvideWindowSizeClass {
            CompositionLocalProvider(
                LocalPlatformUiScale provides PlatformUiConfig.elementScale,
            ) {
            Box(Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .safeContentPadding()
                        .fillMaxSize(),
                ) {
                if (!appReady) {
                    Box(Modifier.fillMaxSize())
                } else {
                val currentSession = session
                if (currentSession == null) {
                    LoginScreen(
                        onAuthenticate = { login, password ->
                            schoolApp.auth.authenticate(login, password)?.let {
                                session = it
                                selectedModule = it.modules.firstOrNull() ?: ModuleKey.Home
                                true
                            } ?: false
                        },
                    )
                } else {
                    MainShell(
                        app = schoolApp,
                        session = currentSession,
                        selectedModule = selectedModule,
                        syncStatus = syncStatus,
                        connectionQuality = connectionQuality,
                        isSyncing = isSyncing,
                        refreshKey = refreshKey,
                        themeMode = themeMode,
                        onThemeModeChange = { themeMode = it },
                        onModuleSelected = { navigateToModule(it) },
                        onLogout = { session = null },
                        onMutated = {
                            refreshKey += 1
                            syncStatus = schoolApp.sync.status()
                        },
                        onSync = { runSync() },
                    )
                    AppFeedbackDialog(feedback = syncFeedback, onDismiss = { syncFeedback = null })
                }
                }
                }
                SyncLoadingOverlay(
                    visible = isSyncing || !appReady,
                    message = if (!appReady) "Загрузка данных из облака…" else "Синхронизация данных…",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }
}

@Composable
private fun LoginScreen(
    onAuthenticate: (String, String) -> Boolean,
) {
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    val palette = LocalAppPalette.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(if (PlatformUiConfig.useDedicatedMobileUi) scaledDp(16.dp) else 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val compact = PlatformUiConfig.useDedicatedMobileUi || maxWidth < 900.dp
        val loginCard = @Composable {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surfaceCard),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Добро пожаловать", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text(
                        "Войдите в систему для продолжения",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    AppIcon(size = 56.dp)

                    OutlinedTextField(
                        value = login,
                        onValueChange = {
                            login = it
                            feedback = null
                        },
                        label = { Text("Логин") },
                        placeholder = { Text("Введите логин") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    PasswordTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            feedback = null
                        },
                        label = "Пароль",
                        placeholder = "Введите пароль",
                    )

                    Button(
                        onClick = {
                            val success = onAuthenticate(login.trim(), password)
                            if (!success) {
                                feedback = errorFeedback(
                                    message = "Неверный логин или пароль.",
                                    title = "Ошибка входа",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Войти в систему")
                    }
                }
            }
        }

        AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })

        if (compact) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MarketingPanel(modifier = Modifier.fillMaxWidth())
                loginCard()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 1100.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarketingPanel(modifier = Modifier.weight(0.6f))
                Box(Modifier.weight(0.4f)) { loginCard() }
            }
        }
    }
}

@Composable
private fun MarketingPanel(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(110.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(size = 110.dp)
        }
        Text("S-app", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Text(
            "Система управления успеваемостью и посещаемостью учеников",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureBadge("📘", "Электронный журнал", "Оценки, посещаемость, ДЗ", Modifier.weight(1f))
            FeatureBadge("📁", "Справочники", "Ученики, классы, педагоги", Modifier.weight(1f))
        }
        val compact = LocalWindowSizeClass.current.isCompact()
        if (!compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureBadge("📊", "Аналитика", "Отчеты по успеваемости", Modifier.weight(1f))
                FeatureBadge("🔔", "Уведомления", "Для родителей и учеников", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FeatureBadge(icon: String, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Card(
        modifier = modifier.height(108.dp),
        colors = CardDefaults.cardColors(containerColor = palette.paperBackground),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(icon, fontSize = 22.sp)
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.onPaper,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onPaperMuted,
            )
        }
    }
}

@Composable
private fun MainShell(
    app: SchoolApp,
    session: Session,
    selectedModule: ModuleKey,
    syncStatus: SyncStatus,
    connectionQuality: ConnectionQuality,
    isSyncing: Boolean,
    refreshKey: Int,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onModuleSelected: (ModuleKey) -> Unit,
    onLogout: () -> Unit,
    onMutated: () -> Unit,
    onSync: () -> Unit,
) {
    val sizeClass = LocalWindowSizeClass.current
    val compact = PlatformUiConfig.useDedicatedMobileUi || sizeClass.isCompact()
    var sidebarOpen by remember { mutableStateOf(false) }
    val contentPadding = sizeClass.contentPadding()
    val palette = LocalAppPalette.current
    val shellSpacing = if (PlatformUiConfig.useDedicatedMobileUi) scaledDp(10.dp) else 14.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Row(Modifier.fillMaxSize()) {
            if (!compact) {
                Sidebar(
                    session = session,
                    selectedModule = selectedModule,
                    modules = session.modules,
                    syncStatus = syncStatus,
                    width = sizeClass.sidebarWidth(),
                    onModuleSelected = onModuleSelected,
                    onLogout = onLogout,
                    onSync = onSync,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(horizontal = contentPadding, vertical = contentPadding - scaledDp(2.dp)),
                verticalArrangement = Arrangement.spacedBy(shellSpacing),
            ) {
                TopBar(
                    fullName = session.user.fullName,
                    modules = session.modules,
                    selectedModule = selectedModule,
                    showMenuButton = compact,
                    onMenuClick = { sidebarOpen = true },
                    onProfileClick = { onModuleSelected(ModuleKey.Profile) },
                    onModuleSelected = onModuleSelected,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    ModuleContent(
                        app = app,
                        session = session,
                        module = selectedModule,
                        refreshKey = refreshKey,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        onMutated = onMutated,
                    )
                    ConnectionQualityFab(
                        quality = connectionQuality,
                        isSyncing = isSyncing,
                        pendingOperations = syncStatus.pendingOperations,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(scaledDp(6.dp)),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = compact && sidebarOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(40f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { sidebarOpen = false },
            )
        }
        AnimatedVisibility(
            visible = compact && sidebarOpen,
            enter = slideInHorizontally(
                animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                initialOffsetX = { -it },
            ) + fadeIn(tween(240)),
            exit = slideOutHorizontally(
                animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                targetOffsetX = { -it },
            ) + fadeOut(tween(200)),
            modifier = Modifier
                .fillMaxHeight()
                .align(Alignment.CenterStart)
                .zIndex(50f),
        ) {
            Sidebar(
                session = session,
                selectedModule = selectedModule,
                modules = session.modules,
                syncStatus = syncStatus,
                width = sizeClass.sidebarWidth(),
                modifier = Modifier.fillMaxHeight(),
                onModuleSelected = {
                    onModuleSelected(it)
                    sidebarOpen = false
                },
                onLogout = {
                    sidebarOpen = false
                    onLogout()
                },
                onSync = onSync,
            )
        }
    }
}

@Composable
private fun Sidebar(
    session: Session,
    selectedModule: ModuleKey,
    modules: List<ModuleKey>,
    syncStatus: SyncStatus,
    width: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onModuleSelected: (ModuleKey) -> Unit,
    onLogout: () -> Unit,
    onSync: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(palette.sidebar)
            .padding(
                horizontal = scaledDp(12.dp),
                vertical = scaledDp(14.dp),
            ),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppIcon(size = 28.dp)
                Column {
                    Text("S-app", fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                    Text("школьная система", fontSize = 11.sp, color = palette.textMuted)
                }
            }

            Text("НАВИГАЦИЯ", color = palette.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            modules.forEach { module ->
                SidebarItem(
                    title = moduleSidebarTitle(module),
                    selected = selectedModule == module,
                    badge = moduleSidebarBadge(module),
                    iconText = moduleSidebarIcon(module),
                    onClick = { onModuleSelected(module) },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SyncSidebarButton(
                syncStatus = syncStatus,
                onClick = onSync,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selectedModule == ModuleKey.Profile) palette.profileHighlight else Color.Transparent)
                    .clickable { onModuleSelected(ModuleKey.Profile) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("👤", color = palette.onPrimary, fontSize = 14.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(session.user.fullName, fontSize = 12.sp, color = palette.textPrimary, maxLines = 1)
                    Text(session.user.role.title, fontSize = 11.sp, color = palette.textMuted)
                }
            }
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("↩", fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                Text("Выйти")
            }
        }
    }
}

@Composable
private fun SidebarItem(
    title: String,
    selected: Boolean,
    badge: String?,
    iconText: String,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val bg = if (selected) palette.sidebarItemSelected else Color.Transparent
    val textColor = if (selected) palette.onPrimary else palette.sidebarItemText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(iconText, color = textColor, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(title, color = textColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
        badge?.let {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.primaryMuted else palette.sidebarBadgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(it, color = if (selected) palette.onPrimary else palette.sidebarBadgeText, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun TopBar(
    fullName: String,
    modules: List<ModuleKey>,
    selectedModule: ModuleKey,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    onModuleSelected: (ModuleKey) -> Unit,
) {
    val palette = LocalAppPalette.current
    val compact = LocalWindowSizeClass.current.isCompact()
    var searchText by rememberSaveable { mutableStateOf("") }
    val dateLabel = formatTopBarDate(todayIsoDate())
    val searchResults = remember(searchText, modules, selectedModule) {
        val q = searchText.trim()
        if (q.isBlank()) emptyList()
        else modules
            .filter { it != selectedModule }
            .filter { moduleSidebarTitle(it).contains(q, ignoreCase = true) }
            .take(5)
    }
    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showMenuButton) {
                    TextButton(onClick = onMenuClick) { Text("☰", fontSize = 18.sp) }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dateLabel, color = palette.textMuted, fontSize = 12.sp)
                    Text("🔔", fontSize = 12.sp, color = palette.textMuted)
                    Text(
                        fullName,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.clickable(onClick = onProfileClick),
                    )
                }
            }
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Поиск по системе...", color = palette.textMuted) },
                    leadingIcon = { Text("⌕", color = palette.textMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (searchResults.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                    ) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            searchResults.forEach { module ->
                                DropdownMenuItem(
                                    text = { Text(moduleSidebarTitle(module)) },
                                    onClick = {
                                        onModuleSelected(module)
                                        searchText = ""
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Поиск по системе...", color = palette.textMuted) },
                    leadingIcon = { Text("⌕", color = palette.textMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (searchResults.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                    ) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            searchResults.forEach { module ->
                                DropdownMenuItem(
                                    text = { Text(moduleSidebarTitle(module)) },
                                    onClick = {
                                        onModuleSelected(module)
                                        searchText = ""
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(dateLabel, color = palette.textMuted, fontSize = 12.sp)
                Text("🔔", fontSize = 12.sp, color = palette.textMuted)
                Text(
                    fullName,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onProfileClick),
                )
            }
        }
    }
}

private fun formatTopBarDate(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val day = parts[2].trimStart('0').ifEmpty { "0" }
    val month = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    ).getOrNull(parts[1].toIntOrNull()?.minus(1) ?: -1) ?: parts[1]
    val weekday = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
        .getOrElse(isoWeekdayMonFirst(isoDate) - 1) { "" }
    return "$day $month ${parts[0]}, $weekday"
}

@Composable
private fun SyncSidebarButton(
    syncStatus: SyncStatus,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("⟳", fontSize = 14.sp, color = palette.primary)
                Text("Синхронизация", fontSize = 13.sp, color = palette.textPrimary, fontWeight = FontWeight.Medium)
            }
            if (syncStatus.pendingOperations > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.accentRed)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(syncStatus.pendingOperations.toString(), color = palette.onPrimary, fontSize = 10.sp)
                }
            }
        }
        Text(
            syncStatus.lastMessage,
            fontSize = 11.sp,
            color = palette.textMuted,
            maxLines = 2,
        )
        if (syncStatus.lastConflicts > 0) {
            Text(
                "Конфликтов при прошлой синхронизации: ${syncStatus.lastConflicts}",
                fontSize = 10.sp,
                color = palette.accentOrange,
            )
        }
    }
}

@Composable
private fun SyncPanel(syncStatus: SyncStatus, onSync: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Синхронизация", style = MaterialTheme.typography.titleSmall)
            Text(syncStatus.lastMessage)
            Text("Очередь: ${syncStatus.pendingOperations}")
            Button(onClick = onSync, enabled = syncStatus.isOnline) {
                Text("Синхронизировать")
            }
        }
    }
}

@Composable
private fun ModuleContent(
    app: SchoolApp,
    session: Session,
    module: ModuleKey,
    refreshKey: Int,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onMutated: () -> Unit,
) {
    var visitedModules by remember(session.user.id) { mutableStateOf(setOf(module)) }
    LaunchedEffect(module) {
        visitedModules = visitedModules + module
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val modulesToRender = buildList {
            addAll(session.modules)
            if (ModuleKey.Profile in visitedModules) add(ModuleKey.Profile)
        }
        modulesToRender.forEach { mod ->
            if (mod in visitedModules) {
                key(mod) {
                    val visible = mod == module
                    Box(
                        modifier = Modifier
                            .zIndex(if (visible) 1f else -1f)
                            .then(
                                if (visible) Modifier.fillMaxSize()
                                else Modifier.size(0.dp),
                            ),
                    ) {
                        SingleModuleContent(
                            app = app,
                            session = session,
                            module = mod,
                            refreshKey = refreshKey,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onMutated = onMutated,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleModuleContent(
    app: SchoolApp,
    session: Session,
    module: ModuleKey,
    refreshKey: Int,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onMutated: () -> Unit,
) {
    val directoryMutated: () -> Unit = {
        app.sync.markDirectoryDataDirty()
        onMutated()
    }
    when (module) {
        ModuleKey.Home -> HomeScreen(app.homeSql, refreshKey)
        ModuleKey.Schedule -> ScheduleScreen(app.scheduleSql, session, refreshKey)
        ModuleKey.Journal -> JournalScreen(app, session, refreshKey, onMutated)
        ModuleKey.Attendance -> AttendanceScreen(app.attendanceSql, session, refreshKey, onMutated)
        ModuleKey.Grades -> Text("Раздел «Успеваемость» отключён.")
        ModuleKey.Directory -> DirectoryScreen(app.adminSql, refreshKey, directoryMutated)
        ModuleKey.Reports -> AnalyticsScreen(app.analyticsSql, refreshKey)
        ModuleKey.Admin -> AdminScreen(app.adminSql, refreshKey, directoryMutated)
        ModuleKey.Profile -> ProfileScreen(
            session = session,
            profileSql = app.profileSql,
            refreshKey = refreshKey,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
        )
    }
}

@Composable
private fun AdminSection(summary: AdminDirectorySummary) {
    InfoCard(
        title = "Администрирование",
        lines = listOf(
            "Ролей и пользователей готово к управлению: ${summary.users}",
            "Версий расписания: ${summary.scheduleVersions}",
            "Базовые справочники заполнены для пилотного запуска.",
        ),
    )
}

@Composable
private fun InfoCard(title: String, lines: List<String>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            lines.forEach { Text(it) }
        }
    }
}

private fun replacementText(replacement: ScheduleReplacement?): String =
    replacement?.let { "Замена: ${it.note}" }.orEmpty()

private fun moduleSidebarTitle(module: ModuleKey): String = when (module) {
    ModuleKey.Home -> "Главная"
    ModuleKey.Schedule -> "Расписание"
    ModuleKey.Journal -> "Электронный журнал"
    ModuleKey.Directory -> "Справочники"
    ModuleKey.Attendance -> "Посещаемость"
    ModuleKey.Reports -> "Аналитика"
    ModuleKey.Admin -> "Администрирование"
    ModuleKey.Grades -> "Успеваемость"
    ModuleKey.Profile -> "Профиль"
}

private fun moduleSidebarBadge(module: ModuleKey): String? = null

private fun moduleSidebarIcon(module: ModuleKey): String = when (module) {
    ModuleKey.Home -> "⌂"
    ModuleKey.Schedule -> "📅"
    ModuleKey.Journal -> "📘"
    ModuleKey.Directory -> "📁"
    ModuleKey.Attendance -> "✓"
    ModuleKey.Reports -> "📊"
    ModuleKey.Admin -> "⚙"
    ModuleKey.Grades -> "📈"
    ModuleKey.Profile -> "👤"
}
