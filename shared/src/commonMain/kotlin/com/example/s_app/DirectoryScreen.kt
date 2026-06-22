package com.example.s_app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp

private val DirectoryActionsWidth = 100.dp

private sealed class DirectoryDialog {
    data object None : DirectoryDialog()
    data class Create(val tab: DirectoryTab) : DirectoryDialog()
    data class EditClass(val row: DirectoryClassRow) : DirectoryDialog()
    data class EditStudent(val row: DirectoryStudentRow) : DirectoryDialog()
    data class EditTeacher(val row: DirectoryTeacherRow) : DirectoryDialog()
    data class EditSubject(val row: DirectorySubjectRow) : DirectoryDialog()
    data class EditPeriod(val row: DirectoryPeriodRow) : DirectoryDialog()
    data class EditScheduleVersion(val row: DirectoryScheduleVersionRow) : DirectoryDialog()
    data class EditReplacement(val row: DirectoryReplacementRow) : DirectoryDialog()
    data class EditRoom(val row: DirectoryRoomRow) : DirectoryDialog()
    data class EditAcademicYear(val row: DirectoryAcademicYearRow) : DirectoryDialog()
    data class EditClassSubject(val row: DirectoryClassSubjectRow) : DirectoryDialog()
    data class EditBellSchedule(val row: DirectoryBellScheduleRow) : DirectoryDialog()
    data class Delete(val title: String, val onConfirm: () -> Unit) : DirectoryDialog()
}

@Composable
fun DirectoryScreen(adminSql: AdminSqlService, refreshKey: Int = 0, onMutated: () -> Unit) {
    val palette = LocalAppPalette.current
    var localRefresh by remember { mutableStateOf(0) }
    val summary = remember(refreshKey, localRefresh) { adminSql.directorySummary() }
    val classes = remember(refreshKey, localRefresh) { adminSql.directoryClassRows() }
    val students = remember(refreshKey, localRefresh) { adminSql.directoryStudentRows() }
    val teachers = remember(refreshKey, localRefresh) { adminSql.directoryTeacherRows() }
    val subjects = remember(refreshKey, localRefresh) { adminSql.directorySubjectRows() }
    val periods = remember(refreshKey, localRefresh) { adminSql.directoryPeriodRows() }
    val scheduleVersions = remember(refreshKey, localRefresh) { adminSql.directoryScheduleVersionRows() }
    val replacements = remember(refreshKey, localRefresh) { adminSql.directoryReplacementRows() }
    val rooms = remember(refreshKey, localRefresh) { adminSql.directoryRoomRows() }
    val academicYears = remember(refreshKey, localRefresh) { adminSql.directoryAcademicYearRows() }
    val users = remember(refreshKey, localRefresh) { adminSql.directoryUserRows() }
    val classSubjects = remember(refreshKey, localRefresh) { adminSql.directoryClassSubjectRows() }
    val teacherAssignments = remember(refreshKey, localRefresh) { adminSql.directoryTeacherAssignmentRows() }
    val bellSchedules = remember(refreshKey, localRefresh) { adminSql.directoryBellScheduleRows() }
    val roles = remember(refreshKey, localRefresh) { adminSql.directoryRoleRows() }
    val teacherOptions = remember(refreshKey, localRefresh) { adminSql.teacherOptions() }
    val classOptions = remember(refreshKey, localRefresh) { adminSql.classOptions() }
    val periodOptions = remember(refreshKey, localRefresh) { adminSql.periodOptions() }
    val timetableCellOptions = remember(refreshKey, localRefresh) { adminSql.timetableCellOptions() }
    val subjectOptions = remember(refreshKey, localRefresh) { adminSql.subjectOptions() }
    val roomOptions = remember(refreshKey, localRefresh) { adminSql.roomOptions() }
    val studyGroupOptions = remember(refreshKey, localRefresh) { adminSql.studyGroupOptions() }

    var selectedTab by remember { mutableStateOf(DirectoryTab.Classes) }
    var search by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf<DirectoryDialog>(DirectoryDialog.None) }
    var feedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    fun reload() {
        localRefresh += 1
        onMutated()
    }

    fun entityLabel(tab: DirectoryTab): String = when (tab) {
        DirectoryTab.Classes -> "Класс"
        DirectoryTab.Students -> "Ученик"
        DirectoryTab.Teachers -> "Учитель"
        DirectoryTab.Subjects -> "Предмет"
        DirectoryTab.Periods -> "Период"
        DirectoryTab.ScheduleVersions -> "Версия расписания"
        DirectoryTab.Replacements -> "Замена"
        DirectoryTab.Rooms -> "Кабинет"
        DirectoryTab.AcademicYears -> "Учебный год"
        DirectoryTab.ClassSubjects -> "Нагрузка"
        DirectoryTab.TeacherAssignments -> "Назначение"
        DirectoryTab.BellSchedules -> "Расписание звонков"
        DirectoryTab.Roles -> "Роль"
        DirectoryTab.Users -> "Пользователь"
    }

    fun applyResult(result: DirectoryCrudResult, action: DirectorySaveAction, entityLabel: String) {
        when (result) {
            DirectoryCrudResult.Success -> {
                dialog = DirectoryDialog.None
                reload()
                feedback = directorySuccessFeedback(action, entityLabel)
            }
            is DirectoryCrudResult.Error -> {
                feedback = errorFeedback(result.message)
            }
        }
    }

    ScreenScrollColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AdaptiveHeaderRow(
            leading = {
                Column {
                    Text("Справочники", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                    Text("Управление данными школы", color = palette.textMuted, fontSize = 13.sp)
                }
            },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScreenExcelExportButton(onClick = {
                        feedback = exportFeedbackFromResult(
                            exportTableToExcel(
                                directoryExportTable(
                                    tab = selectedTab,
                                    search = search,
                                    classes = classes,
                                    students = students,
                                    teachers = teachers,
                                    subjects = subjects,
                                    periods = periods,
                                    scheduleVersions = scheduleVersions,
                                    replacements = replacements,
                                    rooms = rooms,
                                    academicYears = academicYears,
                                    users = users,
                                    classSubjects = classSubjects,
                                    assignments = teacherAssignments,
                                    bellSchedules = bellSchedules,
                                    roles = roles,
                                ),
                                "Справочник_${selectedTab.name}_${todayIsoDate().replace("-", "")}",
                            ),
                        )
                    })
                    if (directoryTabSupportsCreate(selectedTab)) {
                        Button(
                            onClick = { dialog = DirectoryDialog.Create(selectedTab) },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        ) {
                            Text("+", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text("Добавить")
                        }
                    }
                }
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DirectoryTab.entries.forEach { tab ->
                val count = when (tab) {
                    DirectoryTab.Classes -> summary.classes
                    DirectoryTab.Students -> summary.students
                    DirectoryTab.Teachers -> summary.teachers
                    DirectoryTab.Subjects -> summary.subjects
                    DirectoryTab.Periods -> periods.size
                    DirectoryTab.ScheduleVersions -> summary.scheduleVersions
                    DirectoryTab.Replacements -> replacements.size
                    DirectoryTab.Rooms -> rooms.size
                    DirectoryTab.AcademicYears -> academicYears.size
                    DirectoryTab.Users -> users.size
                    DirectoryTab.ClassSubjects -> classSubjects.size
                    DirectoryTab.TeacherAssignments -> teacherAssignments.size
                    DirectoryTab.BellSchedules -> bellSchedules.size
                    DirectoryTab.Roles -> roles.size
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab; search = "" },
                    label = { Text("${tab.title}  $count") },
                )
            }
        }

        ScreenSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = directorySearchPlaceholder(selectedTab),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surfaceMuted),
        ) {
            ScrollableTableContainer(minWidth = 860.dp) {
                when (selectedTab) {
                    DirectoryTab.Classes -> ClassesTable(
                        rows = classes.filterBySearch(search) { "${it.classLabel} ${it.classTeacher}" },
                        onEdit = { dialog = DirectoryDialog.EditClass(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить класс ${it.classLabel}?") {
                                applyResult(adminSql.deleteClass(it.id), DirectorySaveAction.Delete, it.classLabel)
                            }
                        },
                    )
                    DirectoryTab.Students -> StudentsTable(
                        rows = students.filterBySearch(search) { "${it.fullName} ${it.classLabel}" },
                        onEdit = { dialog = DirectoryDialog.EditStudent(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить ученика ${it.fullName}?") {
                                applyResult(adminSql.deleteStudent(it.id, it.userId), DirectorySaveAction.Delete, it.fullName)
                            }
                        },
                    )
                    DirectoryTab.Teachers -> TeachersTable(
                        rows = teachers.filterBySearch(search) { "${it.fullName} ${it.login}" },
                        onEdit = { dialog = DirectoryDialog.EditTeacher(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить учителя ${it.fullName}?") {
                                applyResult(adminSql.deleteTeacher(it.id, it.userId), DirectorySaveAction.Delete, it.fullName)
                            }
                        },
                    )
                    DirectoryTab.Subjects -> SubjectsTable(
                        rows = subjects.filterBySearch(search) { "${it.name} ${it.shortName}" },
                        onEdit = { dialog = DirectoryDialog.EditSubject(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить предмет ${it.name}?") {
                                applyResult(adminSql.deleteSubject(it.id), DirectorySaveAction.Delete, it.name)
                            }
                        },
                    )
                    DirectoryTab.Periods -> PeriodsTable(
                        rows = periods.filterBySearch(search) { "${it.periodName} ${it.periodType}" },
                        onEdit = { dialog = DirectoryDialog.EditPeriod(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить период ${it.periodName}?") {
                                applyResult(adminSql.deletePeriod(it.id), DirectorySaveAction.Delete, it.periodName)
                            }
                        },
                    )
                    DirectoryTab.ScheduleVersions -> ScheduleVersionsTable(
                        rows = scheduleVersions.filterBySearch(search) { "${it.versionName} ${it.periodLabel}" },
                        onEdit = { dialog = DirectoryDialog.EditScheduleVersion(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить версию ${it.versionName}?") {
                                applyResult(adminSql.deleteScheduleVersion(it.id), DirectorySaveAction.Delete, it.versionName)
                            }
                        },
                    )
                    DirectoryTab.Replacements -> ReplacementsDirectoryTable(
                        rows = replacements.filterBySearch(search) {
                            "${it.replacementDate} ${it.groupName} ${it.originalSubject} ${it.replacementSubject.orEmpty()}"
                        },
                        onEdit = { dialog = DirectoryDialog.EditReplacement(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить замену ${it.groupName}, ${it.lessonNumber} пара?") {
                                applyResult(adminSql.deleteReplacement(it.id), DirectorySaveAction.Delete, "Замена")
                            }
                        },
                    )
                    DirectoryTab.Rooms -> RoomsDirectoryTable(
                        rows = rooms.filterBySearch(search) { "${it.building} ${it.roomNumber}" },
                        onEdit = { dialog = DirectoryDialog.EditRoom(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить кабинет ${it.roomNumber}?") {
                                applyResult(adminSql.deleteRoom(it.id), DirectorySaveAction.Delete, it.roomNumber)
                            }
                        },
                    )
                    DirectoryTab.AcademicYears -> AcademicYearsDirectoryTable(
                        rows = academicYears.filterBySearch(search) { it.yearName },
                        onEdit = { dialog = DirectoryDialog.EditAcademicYear(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить учебный год ${it.yearName}?") {
                                applyResult(adminSql.deleteAcademicYear(it.id), DirectorySaveAction.Delete, it.yearName)
                            }
                        },
                    )
                    DirectoryTab.Users -> UsersDirectoryTable(
                        rows = users.filterBySearch(search) { "${it.fullName} ${it.login} ${it.roleName}" },
                    )
                    DirectoryTab.Roles -> RolesDirectoryTable(
                        rows = roles.filterBySearch(search) { it.roleName },
                    )
                    DirectoryTab.ClassSubjects -> ClassSubjectsDirectoryTable(
                        rows = classSubjects.filterBySearch(search) { "${it.classLabel} ${it.subjectName}" },
                        onEdit = { dialog = DirectoryDialog.EditClassSubject(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить нагрузку ${it.classLabel} · ${it.subjectName}?") {
                                applyResult(adminSql.deleteClassSubject(it.id), DirectorySaveAction.Delete, it.subjectName)
                            }
                        },
                    )
                    DirectoryTab.TeacherAssignments -> TeacherAssignmentsDirectoryTable(
                        rows = teacherAssignments.filterBySearch(search) { "${it.teacherName} ${it.subjectName}" },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить назначение ${it.teacherName}?") {
                                applyResult(adminSql.deleteTeacherAssignment(it.id), DirectorySaveAction.Delete, it.teacherName)
                            }
                        },
                    )
                    DirectoryTab.BellSchedules -> BellSchedulesDirectoryTable(
                        rows = bellSchedules.filterBySearch(search) { it.scheduleName },
                        onEdit = { dialog = DirectoryDialog.EditBellSchedule(it) },
                        onDelete = {
                            dialog = DirectoryDialog.Delete("Удалить ${it.scheduleName}?") {
                                applyResult(adminSql.deleteBellSchedule(it.id), DirectorySaveAction.Delete, it.scheduleName)
                            }
                        },
                    )
                }
            }
        }
    }

    when (val current = dialog) {
        DirectoryDialog.None -> Unit
        is DirectoryDialog.Create -> when (current.tab) {
            DirectoryTab.Classes -> ClassFormDialog(
                title = "Новый класс",
                teacherOptions = teacherOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createClass(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Students -> StudentFormDialog(
                title = "Новый ученик",
                classOptions = classOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createStudent(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Teachers -> TeacherFormDialog(
                title = "Новый учитель",
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createTeacher(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Subjects -> SubjectFormDialog(
                title = "Новый предмет",
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createSubject(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Periods -> PeriodFormDialog(
                title = "Новый период",
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createPeriod(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.ScheduleVersions -> ScheduleVersionFormDialog(
                title = "Новая версия расписания",
                periodOptions = periodOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createScheduleVersion(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Replacements -> ReplacementFormDialog(
                title = "Новая замена",
                timetableCellOptions = timetableCellOptions,
                teacherOptions = teacherOptions,
                subjectOptions = subjectOptions,
                roomOptions = roomOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createReplacement(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Rooms -> RoomFormDialog(
                title = "Новый кабинет",
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createRoom(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.AcademicYears -> AcademicYearFormDialog(
                title = "Новый учебный год",
                initial = AcademicYearDirectoryInput("", todayIsoDate(), shiftIsoDateByYears(todayIsoDate(), 1), false),
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createAcademicYear(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.ClassSubjects -> ClassSubjectFormDialog(
                classOptions = classOptions,
                subjectOptions = subjectOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createClassSubject(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.TeacherAssignments -> TeacherAssignmentFormDialog(
                teacherOptions = teacherOptions,
                studyGroupOptions = studyGroupOptions,
                subjectOptions = subjectOptions,
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createTeacherAssignment(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.BellSchedules -> BellScheduleFormDialog(
                title = "Новое расписание звонков",
                onDismiss = { dialog = DirectoryDialog.None },
                onSave = { applyResult(adminSql.createBellSchedule(it), DirectorySaveAction.Create, entityLabel(current.tab)) },
            )
            DirectoryTab.Users, DirectoryTab.Roles -> Unit
        }
        is DirectoryDialog.EditClass -> ClassFormDialog(
            title = "Редактировать класс",
            teacherOptions = teacherOptions,
            initial = ClassDirectoryInput(
                parallel = current.row.parallel,
                classLetter = current.row.classLetter,
                classTeacherId = current.row.classTeacherId,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateClass(current.row.id, it), DirectorySaveAction.Update, current.row.classLabel) },
        )
        is DirectoryDialog.EditStudent -> StudentFormDialog(
            title = "Редактировать ученика",
            classOptions = classOptions,
            initial = StudentDirectoryInput(
                surname = current.row.surname,
                name = current.row.name,
                patronymic = current.row.patronymic,
                email = current.row.email,
                phone = current.row.phone,
                birthDate = current.row.birthDate,
                gender = current.row.gender,
                address = current.row.address,
                parentPhone = current.row.parentPhone,
                hasSocialBenefits = current.row.hasSocialBenefits,
                classId = current.row.classId,
                login = current.row.login,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateStudent(current.row.id, current.row.userId, it), DirectorySaveAction.Update, current.row.fullName) },
        )
        is DirectoryDialog.EditTeacher -> TeacherFormDialog(
            title = "Редактировать учителя",
            initial = TeacherDirectoryInput(
                surname = current.row.surname,
                name = current.row.name,
                patronymic = current.row.patronymic,
                email = current.row.email,
                phone = current.row.phone,
                login = current.row.login,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateTeacher(current.row.userId, it), DirectorySaveAction.Update, current.row.fullName) },
        )
        is DirectoryDialog.EditSubject -> SubjectFormDialog(
            title = "Редактировать предмет",
            initial = SubjectDirectoryInput(
                name = current.row.name,
                shortName = current.row.shortName,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateSubject(current.row.id, it), DirectorySaveAction.Update, current.row.name) },
        )
        is DirectoryDialog.EditPeriod -> PeriodFormDialog(
            title = "Редактировать период",
            initial = PeriodDirectoryInput(
                periodNumber = current.row.periodNumber,
                periodName = current.row.periodName,
                periodType = current.row.periodType,
                startDate = current.row.startDate,
                endDate = current.row.endDate,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updatePeriod(current.row.id, it), DirectorySaveAction.Update, current.row.periodName) },
        )
        is DirectoryDialog.EditScheduleVersion -> ScheduleVersionFormDialog(
            title = "Редактировать версию расписания",
            periodOptions = periodOptions,
            initial = ScheduleVersionDirectoryInput(
                periodId = current.row.periodId,
                versionName = current.row.versionName,
                effectiveFrom = current.row.effectiveFrom,
                effectiveTo = current.row.effectiveTo,
                isActive = current.row.isActive,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateScheduleVersion(current.row.id, it), DirectorySaveAction.Update, current.row.versionName) },
        )
        is DirectoryDialog.EditReplacement -> ReplacementFormDialog(
            title = "Редактировать замену",
            timetableCellOptions = timetableCellOptions,
            teacherOptions = teacherOptions,
            subjectOptions = subjectOptions,
            roomOptions = roomOptions,
            initial = ReplacementDirectoryInput(
                replacementDate = current.row.replacementDate,
                timetableCellId = current.row.timetableCellId,
                replacementTeacherId = current.row.replacementTeacherId,
                replacementSubjectId = current.row.replacementSubjectId,
                roomId = current.row.roomId,
                replacementKind = current.row.replacementKind,
            ),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateReplacement(current.row.id, it), DirectorySaveAction.Update, "Замена") },
        )
        is DirectoryDialog.EditRoom -> RoomFormDialog(
            title = "Редактировать кабинет",
            initial = RoomDirectoryInput(current.row.roomNumber, current.row.building, current.row.capacity),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateRoom(current.row.id, it), DirectorySaveAction.Update, current.row.roomNumber) },
        )
        is DirectoryDialog.EditAcademicYear -> AcademicYearFormDialog(
            title = "Редактировать учебный год",
            initial = AcademicYearDirectoryInput(current.row.yearName, current.row.startDate, current.row.endDate, current.row.isCurrent),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateAcademicYear(current.row.id, it), DirectorySaveAction.Update, current.row.yearName) },
        )
        is DirectoryDialog.EditClassSubject -> ClassSubjectEditDialog(
            row = current.row,
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { hours ->
                applyResult(adminSql.updateClassSubject(current.row.id, hours), DirectorySaveAction.Update, current.row.subjectName)
            },
        )
        is DirectoryDialog.EditBellSchedule -> BellScheduleFormDialog(
            title = "Редактировать звонки",
            initial = BellScheduleDirectoryInput(current.row.scheduleName, current.row.parallelFrom, current.row.parallelTo, current.row.isDefault),
            onDismiss = { dialog = DirectoryDialog.None },
            onSave = { applyResult(adminSql.updateBellSchedule(current.row.id, it), DirectorySaveAction.Update, current.row.scheduleName) },
        )
        is DirectoryDialog.Delete -> AlertDialog(
            onDismissRequest = { dialog = DirectoryDialog.None },
            title = { Text("Подтверждение") },
            text = { Text(current.title) },
            confirmButton = {
                Button(onClick = {
                    current.onConfirm()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = DirectoryDialog.None }) { Text("Отмена") }
            },
        )
    }

    AppFeedbackDialog(feedback = feedback, onDismiss = { feedback = null })
}

@Composable
private fun ClassesTable(
    rows: List<DirectoryClassRow>,
    onEdit: (DirectoryClassRow) -> Unit,
    onDelete: (DirectoryClassRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("КЛАСС", "ПАРАЛЛЕЛЬ", "УЧЕНИКОВ", "КЛАССНЫЙ РУКОВОДИТЕЛЬ", "КАБИНЕТ", ""),
        columnWidths = listOf(90.dp, 120.dp, 110.dp, 240.dp, 110.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(row.classLabel, row.parallelLabel, row.studentsLabel, row.classTeacher, row.roomLabel),
            columnWidths = listOf(90.dp, 120.dp, 110.dp, 240.dp, 110.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = true,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun StudentsTable(
    rows: List<DirectoryStudentRow>,
    onEdit: (DirectoryStudentRow) -> Unit,
    onDelete: (DirectoryStudentRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("ФИО", "ЛОГИН", "КЛАСС", "EMAIL", "ТЕЛЕФОН", "ДАТА РОЖД.", ""),
        columnWidths = listOf(200.dp, 120.dp, 70.dp, 180.dp, 130.dp, 110.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(row.fullName, row.login, row.classLabel, row.email, row.phone, row.birthDate),
            columnWidths = listOf(200.dp, 120.dp, 70.dp, 180.dp, 130.dp, 110.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = false,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun TeachersTable(
    rows: List<DirectoryTeacherRow>,
    onEdit: (DirectoryTeacherRow) -> Unit,
    onDelete: (DirectoryTeacherRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("ФИО", "ЛОГИН", "EMAIL", "ТЕЛЕФОН", ""),
        columnWidths = listOf(240.dp, 140.dp, 220.dp, 160.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(row.fullName, row.login, row.email, row.phone),
            columnWidths = listOf(240.dp, 140.dp, 220.dp, 160.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = false,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun SubjectsTable(
    rows: List<DirectorySubjectRow>,
    onEdit: (DirectorySubjectRow) -> Unit,
    onDelete: (DirectorySubjectRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("ПРЕДМЕТ", "СОКРАЩЕНИЕ", ""),
        columnWidths = listOf(360.dp, 140.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(row.name, row.shortName),
            columnWidths = listOf(360.dp, 140.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = true,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun PeriodsTable(
    rows: List<DirectoryPeriodRow>,
    onEdit: (DirectoryPeriodRow) -> Unit,
    onDelete: (DirectoryPeriodRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("№", "НАЗВАНИЕ", "ТИП", "ДАТА НАЧАЛА", "ДАТА ОКОНЧАНИЯ", ""),
        columnWidths = listOf(50.dp, 220.dp, 120.dp, 130.dp, 130.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(
                row.periodNumber.toString(),
                row.periodName,
                row.periodType,
                row.startDate,
                row.endDate,
            ),
            columnWidths = listOf(50.dp, 220.dp, 120.dp, 130.dp, 130.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = false,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun ScheduleVersionsTable(
    rows: List<DirectoryScheduleVersionRow>,
    onEdit: (DirectoryScheduleVersionRow) -> Unit,
    onDelete: (DirectoryScheduleVersionRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("НАЗВАНИЕ", "ПЕРИОД", "АКТИВНА", "С", "ПО", ""),
        columnWidths = listOf(220.dp, 170.dp, 90.dp, 120.dp, 120.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        DirectoryDataRow(
            cells = listOf(
                row.versionName,
                row.periodLabel,
                if (row.isActive) "Да" else "Нет",
                row.effectiveFrom,
                row.effectiveTo ?: "—",
            ),
            columnWidths = listOf(220.dp, 170.dp, 90.dp, 120.dp, 120.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = true,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun ReplacementsDirectoryTable(
    rows: List<DirectoryReplacementRow>,
    onEdit: (DirectoryReplacementRow) -> Unit,
    onDelete: (DirectoryReplacementRow) -> Unit,
) {
    DirectoryTableHeader(
        columns = listOf("ДАТА", "ГРУППА", "ПАРА", "ВМЕСТО", "ЗАМЕНА", "КАБ.", ""),
        columnWidths = listOf(110.dp, 100.dp, 70.dp, 180.dp, 180.dp, 70.dp, DirectoryActionsWidth),
    )
    rows.forEach { row ->
        val insteadOf = "${row.originalSubject} (${row.originalTeacherSurname})"
        val replacement = when {
            row.replacementKind == "cancel" -> "Отменено"
            row.replacementSubject != null && row.replacementTeacherSurname != null ->
                "${row.replacementSubject} (${row.replacementTeacherSurname})"
            row.replacementSubject != null -> row.replacementSubject
            row.replacementTeacherSurname != null -> row.replacementTeacherSurname
            else -> "—"
        }
        DirectoryDataRow(
            cells = listOf(
                row.replacementDate,
                row.groupName,
                row.lessonNumber.toString(),
                insteadOf,
                replacement,
                row.replacementRoom ?: "—",
            ),
            columnWidths = listOf(110.dp, 100.dp, 70.dp, 180.dp, 180.dp, 70.dp),
            actionsWidth = DirectoryActionsWidth,
            highlightFirst = false,
            onEdit = { onEdit(row) },
            onDelete = { onDelete(row) },
        )
    }
}

@Composable
private fun DirectoryTableHeader(columns: List<String>, columnWidths: List<Dp>) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .widthIn(min = columnWidths.fold(0.dp) { acc, w -> acc + w })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        columns.forEachIndexed { index, title ->
            Text(
                title,
                modifier = Modifier.width(columnWidths[index]),
                color = palette.tableHeader,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun DirectoryDataRow(
    cells: List<String>,
    columnWidths: List<Dp>,
    actionsWidth: Dp,
    highlightFirst: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalAppPalette.current
    HorizontalDivider(color = palette.border)
    Row(
        modifier = Modifier
            .widthIn(min = columnWidths.fold(actionsWidth) { acc, w -> acc + w })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { index, value ->
            Text(
                value,
                modifier = Modifier.width(columnWidths[index]),
                color = if (highlightFirst && index == 0) palette.tableLink else palette.tableText,
                fontWeight = if (highlightFirst && index == 0) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
            )
        }
        Row(modifier = Modifier.width(actionsWidth), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEdit) { Text("✎", color = palette.primary) }
            TextButton(onClick = onDelete) { Text("🗑", color = palette.accentRed) }
        }
    }
}

@Composable
private fun ClassFormDialog(
    title: String,
    teacherOptions: List<DirectoryTeacherOption>,
    initial: ClassDirectoryInput = ClassDirectoryInput(10, "А", null),
    onDismiss: () -> Unit,
    onSave: (ClassDirectoryInput) -> Unit,
) {
    var parallel by remember { mutableStateOf(initial.parallel.toString()) }
    var letter by remember { mutableStateOf(initial.classLetter) }
    var teacherId by remember { mutableStateOf(initial.classTeacherId) }
    var teacherExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                OutlinedTextField(parallel, { parallel = it.filter(Char::isDigit).take(2) }, label = { Text("Параллель") }, singleLine = true)
                OutlinedTextField(letter, { letter = it.uppercase().take(2) }, label = { Text("Буква") }, singleLine = true)
                AppFilterableDropdown(
                    label = "Классный руководитель",
                    selectedLabel = teacherOptions.firstOrNull { it.id == teacherId }?.label ?: "Не назначен",
                    options = listOf("Не назначен") + teacherOptions.map { it.label },
                    onItemSelected = { index ->
                        teacherId = if (index == 0) null else teacherOptions[index - 1].id
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    ClassDirectoryInput(
                        parallel = parallel.toIntOrNull() ?: 1,
                        classLetter = letter,
                        classTeacherId = teacherId,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun StudentFormDialog(
    title: String,
    classOptions: List<DirectoryClassOption>,
    initial: StudentDirectoryInput = StudentDirectoryInput("", "", null, "", "", "2010-01-01", "М", "", "", false, null),
    onDismiss: () -> Unit,
    onSave: (StudentDirectoryInput) -> Unit,
) {
    var surname by remember { mutableStateOf(initial.surname) }
    var name by remember { mutableStateOf(initial.name) }
    var patronymic by remember { mutableStateOf(initial.patronymic.orEmpty()) }
    var email by remember { mutableStateOf(initial.email) }
    var phone by remember { mutableStateOf(initial.phone) }
    var birthDate by remember { mutableStateOf(initial.birthDate) }
    var gender by remember { mutableStateOf(initial.gender) }
    var address by remember { mutableStateOf(initial.address) }
    var parentPhone by remember { mutableStateOf(initial.parentPhone) }
    var hasBenefits by remember { mutableStateOf(initial.hasSocialBenefits) }
    var classId by remember { mutableStateOf(initial.classId) }
    var login by remember { mutableStateOf(initial.login) }
    var password by remember { mutableStateOf("") }
    var classExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isEdit = initial.surname.isNotBlank() || initial.name.isNotBlank()
    val (minBirth, maxBirth) = remember { studentBirthDateRange() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                OutlinedTextField(surname, { surname = it }, label = { Text("Фамилия") }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(patronymic, { patronymic = it }, label = { Text("Отчество") }, singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true)
                PhoneTextField(value = phone, onValueChange = { phone = it }, label = "Телефон")
                AppDatePickerField(
                    label = "Дата рождения",
                    isoDate = birthDate,
                    minDate = minBirth,
                    maxDate = maxBirth,
                    onDateChange = { birthDate = it; error = null },
                )
                OutlinedTextField(gender, { gender = it }, label = { Text("Пол") }, singleLine = true)
                OutlinedTextField(address, { address = it }, label = { Text("Адрес") }, singleLine = true)
                PhoneTextField(value = parentPhone, onValueChange = { parentPhone = it }, label = "Телефон родителя")
                OutlinedTextField(login, { login = it }, label = { Text("Логин") }, singleLine = true)
                PasswordTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Пароль",
                    placeholder = if (isEdit) "Оставьте пустым, чтобы не менять" else "По умолчанию: student123",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasBenefits, onCheckedChange = { hasBenefits = it })
                    Text("Льготы")
                }
                AppExposedDropdown(
                    label = "Класс",
                    selectedLabel = classOptions.firstOrNull { it.id == classId }?.label ?: "Не выбран",
                    expanded = classExpanded,
                    onExpandedChange = { classExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    classOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { classId = option.id; classExpanded = false },
                        )
                    }
                }
                error?.let { Text(it, color = Color(0xFFE25555), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(onClick = {
                validateStudentBirthDate(birthDate)?.let {
                    error = it
                    return@Button
                }
                onSave(
                    StudentDirectoryInput(
                        surname = surname,
                        name = name,
                        patronymic = patronymic.ifBlank { null },
                        email = email,
                        phone = phone,
                        birthDate = birthDate,
                        gender = gender,
                        address = address,
                        parentPhone = parentPhone,
                        hasSocialBenefits = hasBenefits,
                        classId = classId,
                        login = login,
                        password = password,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun TeacherFormDialog(
    title: String,
    initial: TeacherDirectoryInput = TeacherDirectoryInput("", "", null, "", "", ""),
    onDismiss: () -> Unit,
    onSave: (TeacherDirectoryInput) -> Unit,
) {
    var surname by remember { mutableStateOf(initial.surname) }
    var name by remember { mutableStateOf(initial.name) }
    var patronymic by remember { mutableStateOf(initial.patronymic.orEmpty()) }
    var email by remember { mutableStateOf(initial.email) }
    var phone by remember { mutableStateOf(initial.phone) }
    var login by remember { mutableStateOf(initial.login) }
    var password by remember { mutableStateOf("") }
    val isEdit = initial.surname.isNotBlank() || initial.name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                OutlinedTextField(surname, { surname = it }, label = { Text("Фамилия") }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(patronymic, { patronymic = it }, label = { Text("Отчество") }, singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true)
                PhoneTextField(value = phone, onValueChange = { phone = it }, label = "Телефон")
                OutlinedTextField(login, { login = it }, label = { Text("Логин") }, singleLine = true)
                PasswordTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Пароль",
                    placeholder = if (isEdit) "Оставьте пустым, чтобы не менять" else "По умолчанию: teacher123",
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    TeacherDirectoryInput(
                        surname = surname,
                        name = name,
                        patronymic = patronymic.ifBlank { null },
                        email = email,
                        phone = phone,
                        login = login,
                        password = password,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun SubjectFormDialog(
    title: String,
    initial: SubjectDirectoryInput = SubjectDirectoryInput("", ""),
    onDismiss: () -> Unit,
    onSave: (SubjectDirectoryInput) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var shortName by remember { mutableStateOf(initial.shortName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent(maxHeight = 200.dp) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(shortName, { shortName = it }, label = { Text("Сокращение") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(SubjectDirectoryInput(name = name, shortName = shortName))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun PeriodFormDialog(
    title: String,
    initial: PeriodDirectoryInput = PeriodDirectoryInput(1, "", "quarter", "2026-09-01", "2026-10-31"),
    onDismiss: () -> Unit,
    onSave: (PeriodDirectoryInput) -> Unit,
) {
    var periodNumber by remember { mutableStateOf(initial.periodNumber.toString()) }
    var periodName by remember { mutableStateOf(initial.periodName) }
    var periodType by remember { mutableStateOf(initial.periodType) }
    var startDate by remember { mutableStateOf(initial.startDate) }
    var endDate by remember { mutableStateOf(initial.endDate) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                OutlinedTextField(periodNumber, { periodNumber = it.filter(Char::isDigit).take(2) }, label = { Text("Номер") }, singleLine = true)
                OutlinedTextField(periodName, { periodName = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(periodType, { periodType = it }, label = { Text("Тип (quarter/trimester)") }, singleLine = true)
                AppDatePickerField(label = "Дата начала", isoDate = startDate, onDateChange = { startDate = it; error = null })
                AppDatePickerField(
                    label = "Дата окончания",
                    isoDate = endDate,
                    minDate = startDate,
                    onDateChange = { endDate = it; error = null },
                )
                error?.let { Text(it, color = Color(0xFFE25555), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(onClick = {
                validateDateRange(startDate, endDate)?.let {
                    error = it
                    return@Button
                }
                onSave(
                    PeriodDirectoryInput(
                        periodNumber = periodNumber.toIntOrNull() ?: 1,
                        periodName = periodName,
                        periodType = periodType,
                        startDate = startDate,
                        endDate = endDate,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ScheduleVersionFormDialog(
    title: String,
    periodOptions: List<DirectoryPeriodOption>,
    initial: ScheduleVersionDirectoryInput = ScheduleVersionDirectoryInput(
        periodId = periodOptions.firstOrNull()?.id ?: 1L,
        versionName = "",
        effectiveFrom = todayIsoDate(),
        effectiveTo = null,
        isActive = false,
    ),
    onDismiss: () -> Unit,
    onSave: (ScheduleVersionDirectoryInput) -> Unit,
) {
    var periodId by remember { mutableStateOf(initial.periodId) }
    var versionName by remember { mutableStateOf(initial.versionName) }
    var effectiveFrom by remember { mutableStateOf(initial.effectiveFrom) }
    var effectiveTo by remember { mutableStateOf(initial.effectiveTo.orEmpty()) }
    var isActive by remember { mutableStateOf(initial.isActive) }
    var periodExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                AppExposedDropdown(
                    label = "Период",
                    selectedLabel = periodOptions.firstOrNull { it.id == periodId }?.label ?: "Не выбран",
                    expanded = periodExpanded,
                    onExpandedChange = { periodExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    periodOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { periodId = option.id; periodExpanded = false },
                        )
                    }
                }
                OutlinedTextField(versionName, { versionName = it }, label = { Text("Название версии") }, singleLine = true)
                AppDatePickerField(label = "Действует с", isoDate = effectiveFrom, onDateChange = { effectiveFrom = it; error = null })
                AppDatePickerField(
                    label = "Действует по",
                    isoDate = if (effectiveTo.isBlank()) effectiveFrom else effectiveTo,
                    minDate = effectiveFrom,
                    onDateChange = { effectiveTo = it; error = null },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isActive, onCheckedChange = { isActive = it })
                    Text("Сделать активной")
                }
                error?.let { Text(it, color = Color(0xFFE25555), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val toDate = effectiveTo.ifBlank { effectiveFrom }
                validateDateRange(effectiveFrom, toDate, "С", "По")?.let {
                    error = it
                    return@Button
                }
                onSave(
                    ScheduleVersionDirectoryInput(
                        periodId = periodId,
                        versionName = versionName,
                        effectiveFrom = effectiveFrom,
                        effectiveTo = effectiveTo.ifBlank { null },
                        isActive = isActive,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ReplacementFormDialog(
    title: String,
    timetableCellOptions: List<DirectoryTimetableCellOption>,
    teacherOptions: List<DirectoryTeacherOption>,
    subjectOptions: List<DirectorySubjectOption>,
    roomOptions: List<DirectoryRoomOption>,
    initial: ReplacementDirectoryInput = ReplacementDirectoryInput(
        replacementDate = todayIsoDate(),
        timetableCellId = timetableCellOptions.firstOrNull()?.id ?: 1L,
        replacementTeacherId = null,
        replacementSubjectId = null,
        roomId = null,
        replacementKind = "replace",
    ),
    onDismiss: () -> Unit,
    onSave: (ReplacementDirectoryInput) -> Unit,
) {
    var replacementDate by remember { mutableStateOf(initial.replacementDate) }
    var timetableCellId by remember { mutableStateOf(initial.timetableCellId) }
    var replacementTeacherId by remember { mutableStateOf(initial.replacementTeacherId) }
    var replacementSubjectId by remember { mutableStateOf(initial.replacementSubjectId) }
    var roomId by remember { mutableStateOf(initial.roomId) }
    var replacementKind by remember { mutableStateOf(initial.replacementKind) }
    var cellExpanded by remember { mutableStateOf(false) }
    var teacherExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var kindExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ScrollableDialogContent {
                AppDatePickerField(label = "Дата замены", isoDate = replacementDate, onDateChange = { replacementDate = it })
                AppExposedDropdown(
                    label = "Ячейка расписания",
                    selectedLabel = timetableCellOptions.firstOrNull { it.id == timetableCellId }?.label ?: "Не выбрана",
                    expanded = cellExpanded,
                    onExpandedChange = { cellExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    timetableCellOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { timetableCellId = option.id; cellExpanded = false },
                        )
                    }
                }
                AppExposedDropdown(
                    label = "Тип замены",
                    selectedLabel = if (replacementKind == "cancel") "cancel" else "replace",
                    expanded = kindExpanded,
                    onExpandedChange = { kindExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DropdownMenuItem(text = { Text("replace") }, onClick = { replacementKind = "replace"; kindExpanded = false })
                    DropdownMenuItem(text = { Text("cancel") }, onClick = { replacementKind = "cancel"; kindExpanded = false })
                }

                AppExposedDropdown(
                    label = "Учитель замены",
                    selectedLabel = teacherOptions.firstOrNull { it.id == replacementTeacherId }?.label ?: "Без учителя",
                    expanded = teacherExpanded,
                    onExpandedChange = { teacherExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DropdownMenuItem(text = { Text("Без учителя") }, onClick = { replacementTeacherId = null; teacherExpanded = false })
                    teacherOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { replacementTeacherId = option.id; teacherExpanded = false },
                        )
                    }
                }

                AppExposedDropdown(
                    label = "Предмет замены",
                    selectedLabel = subjectOptions.firstOrNull { it.id == replacementSubjectId }?.label ?: "Без предмета",
                    expanded = subjectExpanded,
                    onExpandedChange = { subjectExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DropdownMenuItem(text = { Text("Без предмета") }, onClick = { replacementSubjectId = null; subjectExpanded = false })
                    subjectOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { replacementSubjectId = option.id; subjectExpanded = false },
                        )
                    }
                }

                AppFilterableDropdown(
                    label = "Кабинет",
                    selectedLabel = roomOptions.firstOrNull { it.id == roomId }?.label ?: "Без кабинета",
                    options = listOf("Без кабинета") + roomOptions.map { it.label },
                    onItemSelected = { index ->
                        roomId = if (index == 0) null else roomOptions[index - 1].id
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    ReplacementDirectoryInput(
                        replacementDate = replacementDate,
                        timetableCellId = timetableCellId,
                        replacementTeacherId = replacementTeacherId,
                        replacementSubjectId = replacementSubjectId,
                        roomId = roomId,
                        replacementKind = replacementKind,
                    ),
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun <T> List<T>.filterBySearch(query: String, projector: (T) -> String): List<T> =
    if (query.isBlank()) this else filter { projector(it).contains(query, ignoreCase = true) }
