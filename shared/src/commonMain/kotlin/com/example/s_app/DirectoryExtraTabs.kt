package com.example.s_app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ReportTable

enum class DirectoryTab(val title: String) {
    Classes("Классы"),
    Students("Ученики"),
    Teachers("Учителя"),
    Subjects("Предметы"),
    Periods("Периоды"),
    Rooms("Кабинеты"),
    AcademicYears("Уч. годы"),
    ClassSubjects("Нагрузка"),
    TeacherAssignments("Назначения"),
    BellSchedules("Звонки"),
    Roles("Роли"),
    Users("Пользователи"),
    ScheduleVersions("Версии расп."),
    Replacements("Замены"),
}

fun directoryTabSupportsCreate(tab: DirectoryTab): Boolean =
    tab !in setOf(DirectoryTab.Users, DirectoryTab.Roles)

fun directorySearchPlaceholder(tab: DirectoryTab): String = when (tab) {
    DirectoryTab.Classes -> "Поиск по классам..."
    DirectoryTab.Students -> "Поиск по ученикам..."
    DirectoryTab.Teachers -> "Поиск по учителям..."
    DirectoryTab.Subjects -> "Поиск по предметам..."
    DirectoryTab.Periods -> "Поиск по периодам..."
    DirectoryTab.Rooms -> "Поиск по кабинетам..."
    DirectoryTab.AcademicYears -> "Поиск по учебным годам..."
    DirectoryTab.ClassSubjects -> "Поиск по нагрузке..."
    DirectoryTab.TeacherAssignments -> "Поиск по назначениям..."
    DirectoryTab.BellSchedules -> "Поиск по звонкам..."
    DirectoryTab.Roles -> "Поиск по ролям..."
    DirectoryTab.Users -> "Поиск по пользователям..."
    DirectoryTab.ScheduleVersions -> "Поиск по версиям..."
    DirectoryTab.Replacements -> "Поиск по заменам..."
}

fun directoryExportTable(
    tab: DirectoryTab,
    search: String,
    classes: List<DirectoryClassRow>,
    students: List<DirectoryStudentRow>,
    teachers: List<DirectoryTeacherRow>,
    subjects: List<DirectorySubjectRow>,
    periods: List<DirectoryPeriodRow>,
    scheduleVersions: List<DirectoryScheduleVersionRow>,
    replacements: List<DirectoryReplacementRow>,
    rooms: List<DirectoryRoomRow>,
    academicYears: List<DirectoryAcademicYearRow>,
    users: List<DirectoryUserRow>,
    classSubjects: List<DirectoryClassSubjectRow>,
    assignments: List<DirectoryTeacherAssignmentRow>,
    bellSchedules: List<DirectoryBellScheduleRow>,
    roles: List<DirectoryRoleRow>,
): ReportTable {
    fun <T> List<T>.q(projector: (T) -> String): List<T> =
        if (search.isBlank()) this else filter { projector(it).contains(search, ignoreCase = true) }

    return when (tab) {
        DirectoryTab.Classes -> ReportTable("Классы", headers = listOf("Класс", "Параллель", "Учеников", "Классный руководитель"), rows = classes.q { "${it.classLabel} ${it.classTeacher}" }.map { listOf(it.classLabel, it.parallelLabel, it.studentsLabel, it.classTeacher) })
        DirectoryTab.Students -> ReportTable("Ученики", headers = listOf("ФИО", "Логин", "Класс", "Email"), rows = students.q { "${it.fullName} ${it.classLabel}" }.map { listOf(it.fullName, it.login, it.classLabel, it.email) })
        DirectoryTab.Teachers -> ReportTable("Учителя", headers = listOf("ФИО", "Логин", "Email"), rows = teachers.q { "${it.fullName} ${it.login}" }.map { listOf(it.fullName, it.login, it.email) })
        DirectoryTab.Subjects -> ReportTable("Предметы", headers = listOf("Название", "Сокращение"), rows = subjects.q { "${it.name} ${it.shortName}" }.map { listOf(it.name, it.shortName) })
        DirectoryTab.Periods -> ReportTable("Периоды", headers = listOf("Название", "Тип", "С", "По"), rows = periods.q { "${it.periodName} ${it.periodType}" }.map { listOf(it.periodName, it.periodType, it.startDate, it.endDate) })
        DirectoryTab.ScheduleVersions -> ReportTable("Версии расписания", headers = listOf("Версия", "Период", "С", "По", "Активна"), rows = scheduleVersions.q { "${it.versionName} ${it.periodLabel}" }.map { listOf(it.versionName, it.periodLabel, it.effectiveFrom, it.effectiveTo ?: "—", if (it.isActive) "Да" else "Нет") })
        DirectoryTab.Replacements -> ReportTable("Замены", headers = listOf("Дата", "Группа", "Пара", "Вместо", "Замена"), rows = replacements.q { "${it.replacementDate} ${it.groupName}" }.map { listOf(it.replacementDate, it.groupName, it.lessonNumber.toString(), it.originalSubject, it.replacementSubject ?: "—") })
        DirectoryTab.Rooms -> ReportTable("Кабинеты", headers = listOf("Корпус", "Кабинет", "Вместимость"), rows = rooms.q { "${it.building} ${it.roomNumber}" }.map { listOf(it.building, it.roomNumber, it.capacity.toString()) })
        DirectoryTab.AcademicYears -> ReportTable("Учебные годы", headers = listOf("Название", "С", "По", "Текущий"), rows = academicYears.q { it.yearName }.map { listOf(it.yearName, it.startDate, it.endDate, if (it.isCurrent) "Да" else "Нет") })
        DirectoryTab.Users -> ReportTable("Пользователи", headers = listOf("ФИО", "Логин", "Роль", "Email"), rows = users.q { "${it.fullName} ${it.login} ${it.roleName}" }.map { listOf(it.fullName, it.login, it.roleName, it.email) })
        DirectoryTab.ClassSubjects -> ReportTable("Нагрузка классов", headers = listOf("Класс", "Предмет", "Часов/нед"), rows = classSubjects.q { "${it.classLabel} ${it.subjectName}" }.map { listOf(it.classLabel, it.subjectName, it.hoursPerWeek.toString()) })
        DirectoryTab.TeacherAssignments -> ReportTable("Назначения", headers = listOf("Учитель", "Класс", "Группа", "Предмет"), rows = assignments.q { "${it.teacherName} ${it.subjectName}" }.map { listOf(it.teacherName, it.classLabel, it.groupName, it.subjectName) })
        DirectoryTab.BellSchedules -> ReportTable("Звонки", headers = listOf("Название", "Параллели", "По умолчанию"), rows = bellSchedules.q { it.scheduleName }.map { listOf(it.scheduleName, "${it.parallelFrom}–${it.parallelTo}", if (it.isDefault) "Да" else "Нет") })
        DirectoryTab.Roles -> ReportTable("Роли", headers = listOf("ID", "Название"), rows = roles.q { it.roleName }.map { listOf(it.id.toString(), it.roleName) })
    }
}

@Composable
private fun ExtraTableHeader(columns: List<String>, widths: List<Dp>) {
    val palette = LocalAppPalette.current
    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        columns.forEachIndexed { i, title ->
            Text(title, Modifier.width(widths[i]), color = palette.tableHeader, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ExtraDirectoryRow(
    cells: List<String>,
    widths: List<Dp>,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val palette = LocalAppPalette.current
    HorizontalDivider(color = palette.border)
    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { i, value ->
            Text(value, Modifier.width(widths[i]), color = palette.tableText, fontSize = 13.sp)
        }
        if (onEdit != null || onDelete != null) {
            Row(Modifier.width(100.dp), horizontalArrangement = Arrangement.End) {
                onEdit?.let { Text("✎", Modifier.clickable(onClick = it), color = Color(0xFF2F6FED), fontWeight = FontWeight.Medium) }
                onDelete?.let { Text("🗑", Modifier.clickable(onClick = it).padding(start = 8.dp), color = Color(0xFFE25555)) }
            }
        }
    }
}

@Composable
fun RoomsDirectoryTable(rows: List<DirectoryRoomRow>, onEdit: (DirectoryRoomRow) -> Unit, onDelete: (DirectoryRoomRow) -> Unit) {
    ExtraTableHeader(listOf("КОРПУС", "КАБИНЕТ", "МЕСТ", ""), listOf(140.dp, 120.dp, 80.dp, 100.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.building, row.roomNumber, row.capacity.toString()), listOf(140.dp, 120.dp, 80.dp), { onEdit(row) }, { onDelete(row) }) }
}

@Composable
fun AcademicYearsDirectoryTable(rows: List<DirectoryAcademicYearRow>, onEdit: (DirectoryAcademicYearRow) -> Unit, onDelete: (DirectoryAcademicYearRow) -> Unit) {
    ExtraTableHeader(listOf("ГОД", "С", "ПО", "ТЕКУЩИЙ", ""), listOf(180.dp, 110.dp, 110.dp, 90.dp, 100.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.yearName, row.startDate, row.endDate, if (row.isCurrent) "Да" else "Нет"), listOf(180.dp, 110.dp, 110.dp, 90.dp), { onEdit(row) }, { onDelete(row) }) }
}

@Composable
fun UsersDirectoryTable(rows: List<DirectoryUserRow>) {
    ExtraTableHeader(listOf("ФИО", "ЛОГИН", "РОЛЬ", "EMAIL", "СТАТУС"), listOf(200.dp, 120.dp, 130.dp, 180.dp, 90.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.fullName, row.login, row.roleName, row.email, if (row.isActive) "Активен" else "Неактивен"), listOf(200.dp, 120.dp, 130.dp, 180.dp, 90.dp), null, null) }
}

@Composable
fun RolesDirectoryTable(rows: List<DirectoryRoleRow>) {
    ExtraTableHeader(listOf("ID", "РОЛЬ"), listOf(80.dp, 300.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.id.toString(), row.roleName), listOf(80.dp, 300.dp), null, null) }
}

@Composable
fun ClassSubjectsDirectoryTable(rows: List<DirectoryClassSubjectRow>, onEdit: (DirectoryClassSubjectRow) -> Unit, onDelete: (DirectoryClassSubjectRow) -> Unit) {
    ExtraTableHeader(listOf("КЛАСС", "ПРЕДМЕТ", "Ч/НЕД", ""), listOf(90.dp, 220.dp, 80.dp, 100.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.classLabel, row.subjectName, row.hoursPerWeek.toString()), listOf(90.dp, 220.dp, 80.dp), { onEdit(row) }, { onDelete(row) }) }
}

@Composable
fun TeacherAssignmentsDirectoryTable(rows: List<DirectoryTeacherAssignmentRow>, onDelete: (DirectoryTeacherAssignmentRow) -> Unit) {
    ExtraTableHeader(listOf("УЧИТЕЛЬ", "КЛАСС", "ГРУППА", "ПРЕДМЕТ", ""), listOf(180.dp, 70.dp, 120.dp, 160.dp, 100.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.teacherName, row.classLabel, row.groupName, row.subjectName), listOf(180.dp, 70.dp, 120.dp, 160.dp), null, { onDelete(row) }) }
}

@Composable
fun BellSchedulesDirectoryTable(rows: List<DirectoryBellScheduleRow>, onEdit: (DirectoryBellScheduleRow) -> Unit, onDelete: (DirectoryBellScheduleRow) -> Unit) {
    ExtraTableHeader(listOf("НАЗВАНИЕ", "ПАРАЛЛЕЛИ", "ПО УМОЛЧ.", ""), listOf(220.dp, 120.dp, 100.dp, 100.dp))
    rows.forEach { row -> ExtraDirectoryRow(listOf(row.scheduleName, "${row.parallelFrom}–${row.parallelTo}", if (row.isDefault) "Да" else "Нет"), listOf(220.dp, 120.dp, 100.dp), { onEdit(row) }, { onDelete(row) }) }
}

@Composable
fun RoomFormDialog(title: String, initial: RoomDirectoryInput = RoomDirectoryInput("", "Корпус 1", 30), onDismiss: () -> Unit, onSave: (RoomDirectoryInput) -> Unit) {
    var roomNumber by remember { mutableStateOf(initial.roomNumber) }
    var building by remember { mutableStateOf(initial.building) }
    var capacity by remember { mutableStateOf(initial.capacity.toString()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(roomNumber, { roomNumber = it }, label = { Text("Номер кабинета") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(building, { building = it }, label = { Text("Корпус") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(capacity, { capacity = it.filter(Char::isDigit).take(3) }, label = { Text("Вместимость") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { Button(onClick = { onSave(RoomDirectoryInput(roomNumber, building, capacity.toIntOrNull() ?: 30)) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
fun AcademicYearFormDialog(title: String, initial: AcademicYearDirectoryInput, onDismiss: () -> Unit, onSave: (AcademicYearDirectoryInput) -> Unit) {
    var yearName by remember { mutableStateOf(initial.yearName) }
    var startDate by remember { mutableStateOf(initial.startDate) }
    var endDate by remember { mutableStateOf(initial.endDate) }
    var isCurrent by remember { mutableStateOf(initial.isCurrent) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(yearName, { yearName = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            AppDatePickerField("Дата начала", startDate, { startDate = it; error = null })
            AppDatePickerField("Дата окончания", endDate, minDate = startDate, onDateChange = { endDate = it; error = null })
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isCurrent, { isCurrent = it }); Text("Текущий учебный год") }
            error?.let { Text(it, color = Color(0xFFE25555), fontSize = 13.sp) }
        }
    }, confirmButton = {
        Button(onClick = {
            validateDateRange(startDate, endDate)?.let { error = it; return@Button }
            onSave(AcademicYearDirectoryInput(yearName, startDate, endDate, isCurrent))
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
fun ClassSubjectFormDialog(classOptions: List<DirectoryClassOption>, subjectOptions: List<DirectorySubjectOption>, initial: ClassSubjectDirectoryInput = ClassSubjectDirectoryInput(classOptions.firstOrNull()?.id ?: 1L, subjectOptions.firstOrNull()?.id ?: 1L, 2), onDismiss: () -> Unit, onSave: (ClassSubjectDirectoryInput) -> Unit) {
    var classId by remember { mutableStateOf(initial.classId) }
    var subjectId by remember { mutableStateOf(initial.subjectId) }
    var hours by remember { mutableStateOf(initial.hoursPerWeek.toString()) }
    var classExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Нагрузка класса") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppExposedDropdown("Класс", classOptions.firstOrNull { it.id == classId }?.label ?: "—", classExpanded, { classExpanded = it }, Modifier.fillMaxWidth()) {
                classOptions.forEach { DropdownMenuItem({ Text(it.label) }, { classId = it.id; classExpanded = false }) }
            }
            AppExposedDropdown("Предмет", subjectOptions.firstOrNull { it.id == subjectId }?.label ?: "—", subjectExpanded, { subjectExpanded = it }, Modifier.fillMaxWidth()) {
                subjectOptions.forEach { DropdownMenuItem({ Text(it.label) }, { subjectId = it.id; subjectExpanded = false }) }
            }
            OutlinedTextField(hours, { hours = it.filter(Char::isDigit).take(2) }, label = { Text("Часов в неделю") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { Button(onClick = { onSave(ClassSubjectDirectoryInput(classId, subjectId, hours.toIntOrNull() ?: 2)) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
fun ClassSubjectEditDialog(row: DirectoryClassSubjectRow, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var hours by remember { mutableStateOf(row.hoursPerWeek.toString()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Редактировать нагрузку") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${row.classLabel} · ${row.subjectName}")
            OutlinedTextField(hours, { hours = it.filter(Char::isDigit).take(2) }, label = { Text("Часов в неделю") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { Button(onClick = { onSave(hours.toIntOrNull() ?: row.hoursPerWeek) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
fun TeacherAssignmentFormDialog(teacherOptions: List<DirectoryTeacherOption>, studyGroupOptions: List<DirectoryStudyGroupOption>, subjectOptions: List<DirectorySubjectOption>, onDismiss: () -> Unit, onSave: (TeacherAssignmentDirectoryInput) -> Unit) {
    var teacherId by remember { mutableStateOf(teacherOptions.firstOrNull()?.id ?: 1L) }
    var groupId by remember { mutableStateOf(studyGroupOptions.firstOrNull()?.id ?: 1L) }
    var subjectId by remember { mutableStateOf(subjectOptions.firstOrNull()?.id ?: 1L) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Назначение учителя") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterableDropdown(
                label = "Учитель",
                selectedLabel = teacherOptions.firstOrNull { it.id == teacherId }?.label ?: "—",
                options = teacherOptions.map { it.label },
                onItemSelected = { index -> teacherId = teacherOptions[index].id },
                modifier = Modifier.fillMaxWidth(),
            )
            AppFilterableDropdown(
                label = "Группа",
                selectedLabel = studyGroupOptions.firstOrNull { it.id == groupId }?.label ?: "—",
                options = studyGroupOptions.map { it.label },
                onItemSelected = { index -> groupId = studyGroupOptions[index].id },
                modifier = Modifier.fillMaxWidth(),
            )
            AppFilterableDropdown(
                label = "Предмет",
                selectedLabel = subjectOptions.firstOrNull { it.id == subjectId }?.label ?: "—",
                options = subjectOptions.map { it.label },
                onItemSelected = { index -> subjectId = subjectOptions[index].id },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }, confirmButton = { Button(onClick = { onSave(TeacherAssignmentDirectoryInput(teacherId, groupId, subjectId)) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
fun BellScheduleFormDialog(title: String, initial: BellScheduleDirectoryInput = BellScheduleDirectoryInput("Основное", 1, 11, true), onDismiss: () -> Unit, onSave: (BellScheduleDirectoryInput) -> Unit) {
    var name by remember { mutableStateOf(initial.scheduleName) }
    var from by remember { mutableStateOf(initial.parallelFrom.toString()) }
    var to by remember { mutableStateOf(initial.parallelTo.toString()) }
    var isDefault by remember { mutableStateOf(initial.isDefault) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(from, { from = it.filter(Char::isDigit).take(2) }, label = { Text("Параллель от") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(to, { to = it.filter(Char::isDigit).take(2) }, label = { Text("Параллель до") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isDefault, { isDefault = it }); Text("По умолчанию") }
        }
    }, confirmButton = { Button(onClick = { onSave(BellScheduleDirectoryInput(name, from.toIntOrNull() ?: 1, to.toIntOrNull() ?: 11, isDefault)) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}
