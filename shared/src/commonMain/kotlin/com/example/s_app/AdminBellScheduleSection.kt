package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AdminBellScheduleSection(
    adminSql: AdminSqlService,
    search: String,
    refreshKey: Int,
    onMutated: () -> Unit,
    onFeedback: (AppFeedbackState) -> Unit,
) {
    val palette = LocalAppPalette.current
    var localRefresh by remember { mutableStateOf(0) }
    val schedules = remember(refreshKey, localRefresh) { adminSql.directoryBellScheduleRows() }
    val filtered = remember(schedules, search) {
        val q = search.trim()
        if (q.isBlank()) schedules
        else schedules.filter { "${it.scheduleName} ${it.parallelFrom} ${it.parallelTo}".contains(q, ignoreCase = true) }
    }
    var selectedScheduleId by remember(filtered, schedules) {
        mutableLongStateOf(
            filtered.firstOrNull { it.isDefault }?.id
                ?: filtered.firstOrNull()?.id
                ?: schedules.firstOrNull()?.id
                ?: 0L,
        )
    }
    val periods = remember(refreshKey, localRefresh, selectedScheduleId) {
        if (selectedScheduleId > 0L) adminSql.directoryBellPeriodRows(selectedScheduleId)
        else emptyList()
    }

    var scheduleDialogOpen by remember { mutableStateOf(false) }
    var scheduleEditRow by remember { mutableStateOf<DirectoryBellScheduleRow?>(null) }
    var periodDialogOpen by remember { mutableStateOf(false) }
    var periodEditRow by remember { mutableStateOf<DirectoryBellPeriodRow?>(null) }

    fun reload() {
        localRefresh += 1
        onMutated()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Расписание звонков", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Режимы звонков и время начала/окончания уроков", fontSize = 12.sp, color = palette.textMuted)
                }
                OutlinedButton(onClick = { scheduleEditRow = null; scheduleDialogOpen = true }) {
                    Text("+ Режим")
                }
            }

            if (filtered.isEmpty()) {
                Text("Режимы звонков не созданы", color = palette.textMuted, fontSize = 13.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filtered.forEach { schedule ->
                        val selected = selectedScheduleId == schedule.id
                        OutlinedButton(
                            onClick = { selectedScheduleId = schedule.id },
                            modifier = if (selected) Modifier.background(palette.primaryContainer, RoundedCornerShape(8.dp)) else Modifier,
                        ) {
                            Text(
                                "${schedule.scheduleName} (${schedule.parallelFrom}–${schedule.parallelTo})",
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }

            filtered.forEach { schedule ->
                if (schedule.id != selectedScheduleId) return@forEach
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (schedule.isDefault) "По умолчанию · время подтягивается в расписание" else "Дополнительный режим",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                    )
                    TextButton(onClick = { scheduleEditRow = schedule; scheduleDialogOpen = true }) { Text("Изменить") }
                    TextButton(onClick = {
                        when (val result = adminSql.deleteBellSchedule(schedule.id)) {
                            DirectoryCrudResult.Success -> {
                                selectedScheduleId = filtered.firstOrNull { it.id != schedule.id }?.id ?: 0L
                                reload()
                                onFeedback(successFeedback("Режим звонков удалён"))
                            }
                            is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                        }
                    }) { Text("Удалить", color = palette.accentRed) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Звонки", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                OutlinedButton(
                    onClick = {
                        if (selectedScheduleId <= 0L) {
                            onFeedback(errorFeedback("Сначала выберите или создайте режим звонков"))
                            return@OutlinedButton
                        }
                        periodEditRow = null
                        periodDialogOpen = true
                    },
                    enabled = selectedScheduleId > 0L,
                ) { Text("+ Звонок") }
            }

            if (selectedScheduleId <= 0L) {
                Text("Выберите режим звонков", color = palette.textMuted, fontSize = 13.sp)
            } else if (periods.isEmpty()) {
                Text("Звонки для выбранного режима не заданы", color = palette.textMuted, fontSize = 13.sp)
            } else if (PlatformUiConfig.useDedicatedMobileUi) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    periods.forEach { period ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = palette.paperBackground),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${period.lessonNumber} урок",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = palette.onPaper,
                                    )
                                    Text(
                                        "${period.startTime.take(5)} — ${period.endTime.take(5)}",
                                        fontSize = 13.sp,
                                        color = palette.onPaperMuted,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        "Изменить",
                                        modifier = Modifier.clickable {
                                            periodEditRow = period
                                            periodDialogOpen = true
                                        },
                                        color = palette.primary,
                                        fontSize = 13.sp,
                                    )
                                    Text(
                                        "Удалить",
                                        modifier = Modifier.clickable {
                                            when (val result = adminSql.deleteBellPeriod(period.id, selectedScheduleId)) {
                                                DirectoryCrudResult.Success -> {
                                                    reload()
                                                    onFeedback(successFeedback("Звонок удалён"))
                                                }
                                                is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                                            }
                                        },
                                        color = palette.accentRed,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .background(palette.paperBackground)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("№", Modifier.width(40.dp), color = palette.onPaperMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("Начало", Modifier.width(90.dp), color = palette.onPaperMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("Конец", Modifier.width(90.dp), color = palette.onPaperMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("", Modifier.width(80.dp))
                }
                periods.forEach { period ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .background(palette.paperBackground)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(period.lessonNumber.toString(), Modifier.width(40.dp), color = palette.onPaper, fontSize = 13.sp)
                        Text(period.startTime.take(5), Modifier.width(90.dp), color = palette.onPaper, fontSize = 13.sp)
                        Text(period.endTime.take(5), Modifier.width(90.dp), color = palette.onPaper, fontSize = 13.sp)
                        Row(Modifier.width(80.dp), horizontalArrangement = Arrangement.End) {
                            Text("✎", Modifier.clickable { periodEditRow = period; periodDialogOpen = true }, color = palette.primary)
                            Text(
                                "🗑",
                                Modifier
                                    .clickable {
                                        when (val result = adminSql.deleteBellPeriod(period.id, selectedScheduleId)) {
                                            DirectoryCrudResult.Success -> {
                                                reload()
                                                onFeedback(successFeedback("Звонок удалён"))
                                            }
                                            is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                                        }
                                    }
                                    .padding(start = 10.dp),
                                color = palette.accentRed,
                            )
                        }
                    }
                }
            }
        }
    }

    if (scheduleDialogOpen) {
        BellScheduleFormDialog(
            title = if (scheduleEditRow == null) "Новый режим звонков" else "Редактировать режим",
            initial = scheduleEditRow?.let {
                BellScheduleDirectoryInput(it.scheduleName, it.parallelFrom, it.parallelTo, it.isDefault)
            } ?: BellScheduleDirectoryInput("Основное", 1, 11, true),
            onDismiss = { scheduleDialogOpen = false },
            onSave = { input ->
                val result = scheduleEditRow?.let { adminSql.updateBellSchedule(it.id, input) }
                    ?: adminSql.createBellSchedule(input)
                when (result) {
                    DirectoryCrudResult.Success -> {
                        scheduleDialogOpen = false
                        reload()
                        onFeedback(successFeedback("Режим звонков сохранён${if (input.isDefault) " · расписание обновлено" else ""}"))
                    }
                    is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                }
            },
        )
    }

    if (periodDialogOpen && selectedScheduleId > 0L) {
        BellPeriodFormDialog(
            title = if (periodEditRow == null) "Новый звонок" else "Редактировать звонок",
            initial = periodEditRow?.let {
                BellPeriodDirectoryInput(it.scheduleId, it.lessonNumber, it.startTime, it.endTime)
            } ?: BellPeriodDirectoryInput(
                scheduleId = selectedScheduleId,
                lessonNumber = (periods.maxOfOrNull { it.lessonNumber } ?: 0) + 1,
                startTime = "08:30",
                endTime = "09:15",
            ),
            onDismiss = { periodDialogOpen = false },
            onSave = { input ->
                val result = periodEditRow?.let { adminSql.updateBellPeriod(it.id, input) }
                    ?: adminSql.createBellPeriod(input)
                when (result) {
                    DirectoryCrudResult.Success -> {
                        periodDialogOpen = false
                        reload()
                        onFeedback(successFeedback("Звонок сохранён · расписание обновлено"))
                    }
                    is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                }
            },
        )
    }
}

@Composable
fun BellPeriodFormDialog(
    title: String,
    initial: BellPeriodDirectoryInput,
    onDismiss: () -> Unit,
    onSave: (BellPeriodDirectoryInput) -> Unit,
) {
    var lessonNumber by remember { mutableStateOf(initial.lessonNumber.toString()) }
    var startTime by remember { mutableStateOf(formatTimeMask(initial.startTime.take(5))) }
    var endTime by remember { mutableStateOf(formatTimeMask(initial.endTime.take(5))) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lessonNumber,
                    onValueChange = { lessonNumber = it.filter(Char::isDigit).take(1) },
                    label = { Text("Номер урока") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TimeTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = "Начало",
                )
                TimeTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = "Конец",
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    BellPeriodDirectoryInput(
                        scheduleId = initial.scheduleId,
                        lessonNumber = lessonNumber.toIntOrNull()?.coerceIn(1, 8) ?: 1,
                        startTime = startTime.ifBlank { "08:30" },
                        endTime = endTime.ifBlank { "09:15" },
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
