package com.example.s_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val weekdayLabels = mapOf(
    1 to "Понедельник",
    2 to "Вторник",
    3 to "Среда",
    4 to "Четверг",
    5 to "Пятница",
    6 to "Суббота",
)

@Composable
fun TimetableEditorSection(
    adminSql: AdminSqlService,
    versions: List<DirectoryScheduleVersionRow>,
    activeVersion: DirectoryScheduleVersionRow?,
    search: String,
    refreshKey: Int,
    onMutated: () -> Unit,
    onFeedback: (AppFeedbackState) -> Unit,
) {
    val palette = LocalAppPalette.current
    var selectedVersionId by remember(versions, activeVersion) {
        mutableLongStateOf(activeVersion?.id ?: versions.firstOrNull()?.id ?: 0L)
    }
    val editorRows = remember(selectedVersionId, refreshKey) {
        if (selectedVersionId == 0L) emptyList()
        else adminSql.loadTimetableEditorRows(selectedVersionId)
    }
    val groups = remember(refreshKey) { adminSql.studyGroupOptions() }
    val subjects = remember(refreshKey) { adminSql.subjectOptions() }
    val teachers = remember(refreshKey) { adminSql.teacherOptions() }
    val rooms = remember(refreshKey) { adminSql.roomOptions() }

    val bellTimes = remember(refreshKey) { adminSql.loadBellTimeLabels() }
    val grid = remember(editorRows, groups, search, bellTimes) {
        val columnGroups = groups.map { it.groupName to it.id }
        val built = buildScheduleGridFromEditorRows(editorRows, columnGroups, bellTimes)
        val q = search.trim()
        if (q.isBlank()) {
            built
        } else {
            built.copy(
                rowsByDay = built.rowsByDay.mapValues { (_, rows) ->
                    rows.filter { row ->
                        scheduleDayNames[row.weekday]?.contains(q, ignoreCase = true) == true ||
                            row.timeLabel.contains(q, ignoreCase = true) ||
                            row.cellsByGroup.values.any { it.matchesSearch(q) }
                    }
                }.filterValues { it.isNotEmpty() },
            )
        }
    }

    var cellClick by remember { mutableStateOf<ScheduleCellClick?>(null) }
    var deleteTarget by remember { mutableStateOf<ScheduleLessonCell?>(null) }
    var bellPeriodEdit by remember { mutableStateOf<Pair<Int, DirectoryBellPeriodRow?>?>(null) }
    val bellScheduleId = remember(refreshKey) { adminSql.resolveDefaultBellScheduleId() ?: 0L }
    val bellPeriods = remember(refreshKey, bellScheduleId) {
        if (bellScheduleId > 0L) adminSql.directoryBellPeriodRows(bellScheduleId) else emptyList()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Составление расписания", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    "Нажмите на ячейку для урока или на время для редактирования звонков. По умолчанию — каждую неделю; при необходимости выберите числитель или знаменатель.",
                    fontSize = 12.sp,
                    color = palette.textMuted,
                )
            }

            if (versions.isEmpty()) {
                Text("Сначала создайте версию расписания в справочниках.", color = palette.textMuted)
                return@Column
            }

            VersionPicker(
                versions = versions,
                selectedVersionId = selectedVersionId,
                onSelect = { selectedVersionId = it },
            )

            if (activeVersion?.id != selectedVersionId) {
                Text(
                    "Редактируется неактивная версия. Активируйте её, чтобы изменения отображались в расписании.",
                    fontSize = 12.sp,
                    color = Color(0xFFF59E0B),
                )
            }

            if (grid.groupColumns.isEmpty()) {
                Text("Нет учебных групп для отображения сетки.", color = palette.textMuted)
            } else {
                ScheduleGridCard(
                    grid = grid,
                    interactive = true,
                    onCellClick = { click -> cellClick = click },
                    onTimeClick = { lessonNumber, _ ->
                        if (bellScheduleId <= 0L) {
                            onFeedback(errorFeedback("Сначала настройте расписание звонков"))
                            return@ScheduleGridCard
                        }
                        val period = bellPeriods.firstOrNull { it.lessonNumber == lessonNumber }
                        bellPeriodEdit = lessonNumber to period
                    },
                )
            }
        }
    }

    cellClick?.let { click ->
        val initialRow = editorRows.firstOrNull { it.cellId == click.existing?.cellId }
        val defaultParity = click.existing?.weekParity ?: click.weekParity
        TimetableCellDialog(
            title = if (click.existing != null) "Редактирование урока" else "Новый урок",
            versionId = selectedVersionId,
            initial = initialRow,
            presetWeekday = click.weekday,
            presetLessonNumber = click.lessonNumber,
            presetGroupId = click.studyGroupId,
            presetParity = defaultParity,
            lockSlot = true,
            groups = groups,
            subjects = subjects,
            teachers = teachers,
            rooms = rooms,
            onDismiss = { cellClick = null },
            onDelete = if (click.existing != null) {
                { deleteTarget = click.existing }
            } else {
                null
            },
            onSave = { input ->
                val result = adminSql.saveTimetableCell(click.existing?.cellId, input)
                when (result) {
                    DirectoryCrudResult.Success -> {
                        cellClick = null
                        onMutated()
                        onFeedback(successFeedback("Урок сохранён"))
                    }
                    is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                }
            },
        )
    }

    deleteTarget?.let { lesson ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить урок?") },
            text = { Text("${lesson.subjectName} · ${lesson.teacherName}") },
            confirmButton = {
                Button(onClick = {
                    when (val result = adminSql.deleteTimetableCell(lesson.cellId)) {
                        DirectoryCrudResult.Success -> {
                            deleteTarget = null
                            cellClick = null
                            onMutated()
                            onFeedback(successFeedback("Урок удалён"))
                        }
                        is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                    }
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Отмена") }
            },
        )
    }

    bellPeriodEdit?.let { (lessonNumber, period) ->
        BellPeriodFormDialog(
            title = if (period == null) "Новый звонок · $lessonNumber пара" else "Редактировать звонок · $lessonNumber пара",
            initial = period?.let {
                BellPeriodDirectoryInput(it.scheduleId, it.lessonNumber, it.startTime, it.endTime)
            } ?: BellPeriodDirectoryInput(
                scheduleId = bellScheduleId,
                lessonNumber = lessonNumber,
                startTime = "08:30",
                endTime = "09:15",
            ),
            onDismiss = { bellPeriodEdit = null },
            onSave = { input ->
                val result = period?.let { adminSql.updateBellPeriod(it.id, input) }
                    ?: adminSql.createBellPeriod(input)
                when (result) {
                    DirectoryCrudResult.Success -> {
                        bellPeriodEdit = null
                        onMutated()
                        onFeedback(successFeedback("Звонок сохранён · расписание обновлено"))
                    }
                    is DirectoryCrudResult.Error -> onFeedback(errorFeedback(result.message))
                }
            },
        )
    }
}

@Composable
private fun VersionPicker(
    versions: List<DirectoryScheduleVersionRow>,
    selectedVersionId: Long,
    onSelect: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = versions.firstOrNull { it.id == selectedVersionId }
    AppExposedDropdown(
        label = "Версия расписания",
        selectedLabel = selected?.let { "${it.versionName} (${it.periodLabel})" } ?: "—",
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        versions.forEach { version ->
            DropdownMenuItem(
                text = {
                    Text(
                        buildString {
                            append(version.versionName)
                            append(" · ")
                            append(version.periodLabel)
                            if (version.isActive) append(" · активна")
                        },
                    )
                },
                onClick = {
                    onSelect(version.id)
                    expanded = false
                },
            )
        }
    }
}

@Composable
private fun TimetableCellDialog(
    title: String,
    versionId: Long,
    initial: TimetableEditorRow?,
    presetWeekday: Int,
    presetLessonNumber: Int,
    presetGroupId: Long,
    presetParity: WeekParityMode,
    lockSlot: Boolean,
    groups: List<DirectoryStudyGroupOption>,
    subjects: List<DirectorySubjectOption>,
    teachers: List<DirectoryTeacherOption>,
    rooms: List<DirectoryRoomOption>,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (TimetableCellInput) -> Unit,
) {
    var weekday by remember(initial, presetWeekday) {
        mutableIntStateOf(initial?.weekday ?: presetWeekday)
    }
    var lessonNumber by remember(initial, presetLessonNumber) {
        mutableIntStateOf(initial?.lessonNumber ?: presetLessonNumber)
    }
    var groupId by remember(initial, presetGroupId) {
        mutableLongStateOf(initial?.studyGroupId ?: presetGroupId)
    }
    var subjectId by remember(initial) { mutableLongStateOf(initial?.subjectId ?: subjects.firstOrNull()?.id ?: 0L) }
    var teacherId by remember(initial) { mutableLongStateOf(initial?.teacherId ?: teachers.firstOrNull()?.id ?: 0L) }
    var roomId by remember(initial) { mutableLongStateOf(initial?.roomId ?: rooms.firstOrNull()?.id ?: 0L) }
    var weekParity by remember(initial, presetParity) {
        mutableStateOf(initial?.weekParity ?: presetParity)
    }
    var note by remember(initial) { mutableStateOf(initial?.cellNote.orEmpty()) }

    var weekdayExpanded by remember { mutableStateOf(false) }
    var lessonExpanded by remember { mutableStateOf(false) }
    var groupExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var teacherExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "${weekdayLabels[weekday]}, $lessonNumber пара · ${groups.firstOrNull { it.id == groupId }?.groupName ?: "—"}",
                    fontSize = 13.sp,
                    color = Color(0xFF5B6B82),
                )
                if (!lockSlot) {
                    AppExposedDropdown(
                        label = "День недели",
                        selectedLabel = weekdayLabels[weekday] ?: weekday.toString(),
                        expanded = weekdayExpanded,
                        onExpandedChange = { weekdayExpanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        weekdayLabels.forEach { (day, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { weekday = day; weekdayExpanded = false },
                            )
                        }
                    }
                    AppExposedDropdown(
                        label = "Номер пары",
                        selectedLabel = lessonNumber.toString(),
                        expanded = lessonExpanded,
                        onExpandedChange = { lessonExpanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        (1..8).forEach { n ->
                            DropdownMenuItem(
                                text = { Text("$n пара") },
                                onClick = { lessonNumber = n; lessonExpanded = false },
                            )
                        }
                    }
                    AppExposedDropdown(
                        label = "Группа / класс",
                        selectedLabel = groups.firstOrNull { it.id == groupId }?.label ?: "—",
                        expanded = groupExpanded,
                        onExpandedChange = { groupExpanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        groups.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = { groupId = option.id; groupExpanded = false },
                            )
                        }
                    }
                }
                AppFilterableDropdown(
                    label = "Предмет",
                    selectedLabel = subjects.firstOrNull { it.id == subjectId }?.label ?: "—",
                    options = subjects.map { it.label },
                    onItemSelected = { index -> subjectId = subjects[index].id },
                    modifier = Modifier.fillMaxWidth(),
                )
                AppFilterableDropdown(
                    label = "Учитель",
                    selectedLabel = teachers.firstOrNull { it.id == teacherId }?.label ?: "—",
                    options = teachers.map { it.label },
                    onItemSelected = { index -> teacherId = teachers[index].id },
                    modifier = Modifier.fillMaxWidth(),
                )
                AppFilterableDropdown(
                    label = "Кабинет",
                    selectedLabel = rooms.firstOrNull { it.id == roomId }?.label ?: "—",
                    options = rooms.map { it.label },
                    onItemSelected = { index -> roomId = rooms[index].id },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Неделя", style = MaterialTheme.typography.labelMedium)
                Text(
                    "Не выбирайте — урок каждую неделю (целая ячейка). Числитель или знаменатель — половина ячейки.",
                    fontSize = 11.sp,
                    color = Color(0xFF8A97A8),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekParityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = weekParity == mode,
                            onClick = { weekParity = mode },
                            label = { Text(mode.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Примечание (необязательно)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (groupId == 0L || subjectId == 0L || teacherId == 0L || roomId == 0L) return@Button
                onSave(
                    TimetableCellInput(
                        versionId = versionId,
                        weekday = weekday,
                        lessonNumber = lessonNumber,
                        studyGroupId = groupId,
                        subjectId = subjectId,
                        teacherId = teacherId,
                        roomId = roomId,
                        weekParity = weekParity,
                        cellNote = note.trim().ifBlank { null },
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Удалить", color = Color(0xFFE25555)) }
                }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        },
    )
}
