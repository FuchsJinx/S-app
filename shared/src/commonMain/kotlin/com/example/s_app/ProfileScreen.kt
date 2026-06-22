package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.s_app.export.ReportTable
import androidx.compose.ui.unit.sp

@Composable
fun ProfileScreen(
    session: Session,
    profileSql: ProfileSqlService,
    refreshKey: Int = 0,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val palette = LocalAppPalette.current
    val login = session.user.login.ifBlank { session.user.id.removePrefix("user-") }
    val profile = remember(refreshKey, login) { profileSql.loadProfile(login) }
    var exportFeedback by remember { mutableStateOf<AppFeedbackState?>(null) }
    var search by remember { mutableStateOf("") }
    val initials = remember(profile?.fullName ?: session.user.fullName) {
        profileInitials(profile?.fullName ?: session.user.fullName)
    }

    ScreenScrollColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Профиль",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Text(
                "Данные учётной записи и настройки",
                color = palette.textMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        ScreenSearchExportRow(
            search = search,
            onSearchChange = { search = it },
            searchPlaceholder = "Поиск по полям профиля...",
            onExport = {
                profile?.let { p ->
                    exportFeedback = exportFeedbackFromResult(
                        exportTableToExcel(
                            ReportTable(
                                title = "Профиль пользователя",
                                headers = listOf("Поле", "Значение"),
                                rows = listOf(
                                    listOf("ФИО", p.fullName),
                                    listOf("Логин", p.login),
                                    listOf("Email", p.email),
                                    listOf("Телефон", p.phone),
                                    listOf("Роль", p.roleTitle),
                                    listOf("Класс", p.classLabel ?: "—"),
                                ).filter { (label, value) ->
                                    search.isBlank() || label.contains(search, true) || value.contains(search, true)
                                },
                            ),
                            "Профиль_${todayIsoDate().replace("-", "")}",
                        ),
                    )
                }
            },
        )

        if (profile == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
            ) {
                Text(
                    "Не удалось загрузить профиль",
                    modifier = Modifier.padding(20.dp),
                    color = palette.textMuted,
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(palette.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(profile.fullName, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = palette.textPrimary)
                        Text(profile.roleTitle, color = palette.textMuted, fontSize = 14.sp)
                        Text(
                            if (profile.isActive) "Активен" else "Неактивен",
                            color = if (profile.isActive) palette.accentGreen else palette.accentRed,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            ProfileInfoCard(
                title = "Учётная запись",
                lines = listOf(
                    "Логин" to profile.login,
                    "Роль" to profile.roleTitle,
                ),
            )

            ProfileInfoCard(
                title = "Контакты",
                lines = listOf(
                    "Email" to (profile.email.ifBlank { "—" }),
                    "Телефон" to (profile.phone.ifBlank { "—" }),
                ),
            )

            when {
                profile.studentId != null -> ProfileInfoCard(
                    title = "Ученик",
                    lines = listOf(
                        "Класс" to (profile.classLabel ?: "—"),
                        "ID ученика" to profile.studentId.toString(),
                    ),
                )
                profile.teacherId != null -> ProfileInfoCard(
                    title = "Педагог",
                    lines = listOf(
                        "ID учителя" to profile.teacherId.toString(),
                    ),
                )
            }

            ProfilePasswordCard(
                login = login,
                onChangePassword = { current, newPassword ->
                    profileSql.changePassword(login, current, newPassword)
                },
            )

            ProfileSettingsCard(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
        }

        AppFeedbackDialog(feedback = exportFeedback, onDismiss = { exportFeedback = null })
    }
}

@Composable
private fun ProfilePasswordCard(
    login: String,
    onChangePassword: (String, String) -> PasswordChangeResult,
) {
    val palette = LocalAppPalette.current
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Смена пароля", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            Text(
                "Пароль хранится в базе в виде хэша. Укажите текущий и новый пароль.",
                fontSize = 12.sp,
                color = palette.textMuted,
            )
            PasswordTextField(
                value = currentPassword,
                onValueChange = {
                    currentPassword = it
                    feedback = null
                },
                label = "Текущий пароль",
            )
            PasswordTextField(
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    feedback = null
                },
                label = "Новый пароль",
                placeholder = "Не короче 6 символов",
            )
            PasswordTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    feedback = null
                },
                label = "Подтверждение пароля",
            )
            Button(
                onClick = {
                    when {
                        newPassword != confirmPassword -> {
                            feedback = errorFeedback("Новый пароль и подтверждение не совпадают")
                        }
                        else -> when (val result = onChangePassword(currentPassword, newPassword)) {
                            is PasswordChangeResult.Success -> {
                                feedback = successFeedback("Пароль успешно изменён")
                                currentPassword = ""
                                newPassword = ""
                                confirmPassword = ""
                            }
                            is PasswordChangeResult.Error -> {
                                feedback = errorFeedback(result.message)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Сохранить пароль")
            }
        }
    }

    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@Composable
private fun ProfileSettingsCard(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Настройки", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            Text("Тема оформления", fontSize = 13.sp, color = palette.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.title) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoCard(title: String, lines: List<Pair<String, String>>) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            lines.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, color = palette.textMuted, fontSize = 13.sp)
                    Text(value, color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun profileInitials(fullName: String): String {
    val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[0].first()}${parts[1].first()}".uppercase()
    }
}
