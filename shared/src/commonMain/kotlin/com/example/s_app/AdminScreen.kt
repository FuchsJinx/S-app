package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ReportTable

private enum class AdminTab(val title: String) {
    Roles("Роли и пользователи"),
    Schedule("Расписание"),
}

private enum class AdminScheduleSubTab(val title: String) {
    Versions("Версии и замены"),
    Compose("Составление"),
    Bells("Звонки"),
}

@Composable
fun AdminScreen(
    adminSql: AdminSqlService,
    refreshKey: Int = 0,
    onMutated: () -> Unit = {},
) {
    val palette = LocalAppPalette.current
    var localRefresh by remember { mutableStateOf(0) }
    var selectedTab by remember { mutableStateOf(AdminTab.Roles) }
    var scheduleSubTab by remember { mutableStateOf(AdminScheduleSubTab.Versions) }
    var search by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    val users = remember(refreshKey, localRefresh) { adminSql.directoryUserRows() }
    val roles = remember(refreshKey, localRefresh) { adminSql.roleOptions() }
    val scheduleVersions = remember(refreshKey, localRefresh) { adminSql.directoryScheduleVersionRows() }
    val replacements = remember(refreshKey, localRefresh) { adminSql.directoryReplacementRows() }
    val activeVersion = remember(scheduleVersions) { scheduleVersions.firstOrNull { it.isActive } }

    var roleEditUser by remember { mutableStateOf<DirectoryUserRow?>(null) }
    var roleEditRoleId by remember { mutableStateOf<Long?>(null) }

    fun reload() {
        localRefresh += 1
        onMutated()
    }

    ScreenScrollColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Администрирование",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Text(
                "Управление ролями, пользователями, расписанием и звонками",
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab; search = "" },
                    label = { Text(tab.title) },
                )
            }
        }

        ScreenSearchExportRow(
            search = search,
            onSearchChange = { search = it },
            searchPlaceholder = when (selectedTab) {
                AdminTab.Roles -> "Поиск по ФИО, логину или роли..."
                AdminTab.Schedule -> "Поиск по версии, периоду или дате..."
            },
            onExport = {
                val table = when (selectedTab) {
                    AdminTab.Roles -> ReportTable(
                        title = "Пользователи и роли",
                        headers = listOf("ФИО", "Логин", "Email", "Роль", "Статус"),
                        rows = users.filterBySearch(search) { "${it.fullName} ${it.login} ${it.roleName}" }
                            .map { listOf(it.fullName, it.login, it.email, it.roleName, if (it.isActive) "Активен" else "Неактивен") },
                    )
                    AdminTab.Schedule -> ReportTable(
                        title = "Управление расписанием",
                        headers = listOf("Версия", "Период", "С", "По", "Активна"),
                        rows = buildList {
                            scheduleVersions.filterBySearch(search) { "${it.versionName} ${it.periodLabel}" }
                                .forEach { v ->
                                    add(listOf(v.versionName, v.periodLabel, v.effectiveFrom, v.effectiveTo ?: "—", if (v.isActive) "Да" else "Нет"))
                                }
                            add(listOf("", "", "", "", ""))
                            add(listOf("Замены", "", "", "", ""))
                            replacements.filterBySearch(search) { "${it.replacementDate} ${it.groupName}" }
                                .forEach { r ->
                                    add(listOf(r.replacementDate, r.groupName, r.originalSubject, r.replacementSubject ?: "—", r.replacementKind))
                                }
                        },
                    )
                }
                feedback = exportFeedbackFromResult(
                    exportTableToExcel(table, "Администрирование_${todayIsoDate().replace("-", "")}"),
                )
            },
        )

        when (selectedTab) {
            AdminTab.Roles -> AdminRolesPanel(
                users = users.filterBySearch(search) { "${it.fullName} ${it.login} ${it.roleName} ${it.email}" },
                onEditRole = { user ->
                    roleEditUser = user
                    roleEditRoleId = user.roleId
                },
            )
            AdminTab.Schedule -> AdminSchedulePanel(
                activeVersion = activeVersion,
                versions = scheduleVersions.filterBySearch(search) { "${it.versionName} ${it.periodLabel} ${it.effectiveFrom}" },
                allScheduleVersions = scheduleVersions,
                replacements = replacements.filterBySearch(search) { "${it.replacementDate} ${it.groupName} ${it.originalSubject}" },
                scheduleSubTab = scheduleSubTab,
                onScheduleSubTabChange = { scheduleSubTab = it },
                search = search,
                adminSql = adminSql,
                refreshKey = refreshKey + localRefresh,
                onActivate = { version ->
                    val result = adminSql.updateScheduleVersion(
                        version.id,
                        ScheduleVersionDirectoryInput(
                            periodId = version.periodId,
                            versionName = version.versionName,
                            effectiveFrom = version.effectiveFrom,
                            effectiveTo = version.effectiveTo,
                            isActive = true,
                        ),
                    )
                    if (result is DirectoryCrudResult.Success) reload()
                    else if (result is DirectoryCrudResult.Error) feedback = errorFeedback(result.message)
                },
                onMutated = { reload() },
                onFeedback = { feedback = it },
            )
        }
    }

    roleEditUser?.let { user ->
        var expanded by remember { mutableStateOf(false) }
        val selectedRoleId = roleEditRoleId ?: user.roleId
        AlertDialog(
            onDismissRequest = { roleEditUser = null },
            title = { Text("Роль пользователя") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(user.fullName, fontWeight = FontWeight.SemiBold)
                    Text("Логин: ${user.login}", color = palette.textMuted, fontSize = 13.sp)
                    AppExposedDropdown(
                        label = "Роль",
                        selectedLabel = roles.firstOrNull { it.id == selectedRoleId }?.label ?: "—",
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        roles.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role.label) },
                                onClick = {
                                    roleEditRoleId = role.id
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val roleId = roleEditRoleId ?: return@Button
                    when (val result = adminSql.updateUserRole(user.id, roleId)) {
                        DirectoryCrudResult.Success -> {
                            roleEditUser = null
                            reload()
                            feedback = successFeedback("Роль пользователя обновлена")
                        }
                        is DirectoryCrudResult.Error -> feedback = errorFeedback(result.message)
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { roleEditUser = null }) { Text("Отмена") }
            },
        )
    }

    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@Composable
private fun AdminRolesPanel(
    users: List<DirectoryUserRow>,
    onEditRole: (DirectoryUserRow) -> Unit,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Пользователи системы", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("Назначайте роли: администратор, учитель, ученик, родитель", fontSize = 12.sp, color = palette.textMuted)
            users.forEach { user ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (user.isActive) palette.surfaceMuted else palette.surfaceMuted.copy(alpha = 0.5f))
                        .clickable { onEditRole(user) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF2F6FED).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(user.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?", fontWeight = FontWeight.Bold, color = Color(0xFF2F6FED))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(user.fullName, fontWeight = FontWeight.Medium)
                        Text("${user.login} · ${user.email}", fontSize = 12.sp, color = palette.textMuted)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(roleBadgeColor(user.roleName).copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(user.roleName, color = roleBadgeColor(user.roleName), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Text("✎", color = palette.textMuted)
                }
            }
        }
    }
}

@Composable
private fun AdminSchedulePanel(
    activeVersion: DirectoryScheduleVersionRow?,
    versions: List<DirectoryScheduleVersionRow>,
    allScheduleVersions: List<DirectoryScheduleVersionRow>,
    replacements: List<DirectoryReplacementRow>,
    scheduleSubTab: AdminScheduleSubTab,
    onScheduleSubTabChange: (AdminScheduleSubTab) -> Unit,
    search: String,
    adminSql: AdminSqlService,
    refreshKey: Int,
    onActivate: (DirectoryScheduleVersionRow) -> Unit,
    onMutated: () -> Unit,
    onFeedback: (AppFeedbackState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminScheduleSubTab.entries.forEach { tab ->
                FilterChip(
                    selected = scheduleSubTab == tab,
                    onClick = { onScheduleSubTabChange(tab) },
                    label = { Text(tab.title) },
                )
            }
        }
        when (scheduleSubTab) {
            AdminScheduleSubTab.Versions -> AdminScheduleVersionsPanel(
                activeVersion = activeVersion,
                versions = versions,
                replacements = replacements,
                onActivate = onActivate,
            )
            AdminScheduleSubTab.Compose -> TimetableEditorSection(
                adminSql = adminSql,
                versions = allScheduleVersions,
                activeVersion = activeVersion,
                search = search,
                refreshKey = refreshKey,
                onMutated = onMutated,
                onFeedback = onFeedback,
            )
            AdminScheduleSubTab.Bells -> AdminBellScheduleSection(
                adminSql = adminSql,
                search = search,
                refreshKey = refreshKey,
                onMutated = onMutated,
                onFeedback = onFeedback,
            )
        }
    }
}

@Composable
private fun AdminScheduleVersionsPanel(
    activeVersion: DirectoryScheduleVersionRow?,
    versions: List<DirectoryScheduleVersionRow>,
    replacements: List<DirectoryReplacementRow>,
    onActivate: (DirectoryScheduleVersionRow) -> Unit,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Активная версия расписания", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (activeVersion != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1F9D55).copy(alpha = 0.16f), Color(0xFF2F6FED).copy(alpha = 0.08f)),
                            ),
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(activeVersion.versionName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${activeVersion.periodLabel} · ${activeVersion.effectiveFrom} — ${activeVersion.effectiveTo ?: "∞"}", color = palette.textMuted, fontSize = 13.sp)
                    }
                    Text("✓ Активна", color = Color(0xFF1F9D55), fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text("Активная версия не выбрана. Активируйте одну из версий ниже.", color = palette.textMuted)
            }

            Text("Все версии", fontWeight = FontWeight.SemiBold)
            versions.forEach { version ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(version.versionName, fontWeight = FontWeight.Medium)
                        Text("${version.periodLabel} · ${version.effectiveFrom} — ${version.effectiveTo ?: "∞"}", fontSize = 12.sp, color = palette.textMuted)
                    }
                    if (version.isActive) {
                        Text("Активна", color = Color(0xFF1F9D55), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    } else {
                        OutlinedButton(onClick = { onActivate(version) }) { Text("Активировать") }
                    }
                }
            }

            Text("Последние замены (${replacements.size})", fontWeight = FontWeight.SemiBold)
            replacements.take(8).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(row.replacementDate, modifier = Modifier.widthIn(min = 90.dp), fontSize = 13.sp, color = palette.textMuted)
                    Text(row.groupName, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text("${row.originalSubject} → ${row.replacementSubject ?: "—"}", fontSize = 13.sp, color = palette.textMuted)
                }
            }
            if (replacements.isEmpty()) {
                Text("Замен пока нет", color = palette.textMuted, fontSize = 13.sp)
            }
        }
    }
}

private fun roleBadgeColor(roleName: String): Color = when {
    roleName.contains("Админ", ignoreCase = true) -> Color(0xFF8B5CF6)
    roleName.contains("Учител", ignoreCase = true) -> Color(0xFF2F6FED)
    roleName.contains("Учен", ignoreCase = true) -> Color(0xFF1F9D55)
    roleName.contains("Родит", ignoreCase = true) -> Color(0xFFF59E0B)
    else -> Color(0xFF5B6B82)
}

private fun <T> List<T>.filterBySearch(query: String, fields: (T) -> String): List<T> {
    val q = query.trim()
    if (q.isBlank()) return this
    return filter { fields(it).contains(q, ignoreCase = true) }
}
