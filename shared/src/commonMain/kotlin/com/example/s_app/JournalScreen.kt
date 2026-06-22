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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s_app.export.ReportTable
import kotlin.math.round

private enum class JournalTab { Grades, Absences, Homework }

private enum class DiaryDetailKind { Homework, Grade }

private data class DiaryDetailState(
    val kind: DiaryDetailKind,
    val day: StudentDiaryDay,
    val lesson: StudentDiaryLessonSlot,
)

@Composable
fun JournalScreen(
    app: SchoolApp,
    session: Session,
    refreshKey: Int = 0,
    onMutated: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    var rangeOffset by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableStateOf(JournalTab.Grades) }
    val todayIso = remember { todayIsoDate() }

    val context = remember(refreshKey, refresh) { app.journalSql.loadJournalContext() }
    val classOptions = remember(refreshKey, refresh) { app.journalSql.loadClassOptions() }

    var selectedClassId by remember(refreshKey) { mutableLongStateOf(context.classId) }
    var selectedSubjectId by remember(refreshKey) { mutableLongStateOf(context.subjectId) }

    val subjectOptions = remember(refreshKey, refresh, selectedClassId) {
        app.journalSql.loadSubjectOptions(selectedClassId)
    }

    var appliedFilter by remember { mutableStateOf<JournalFilter?>(null) }
    var filterDialogOpen by remember { mutableStateOf(false) }

    val anchorStart = appliedFilter?.startDate ?: context.defaultStartDate
    val anchorEnd = appliedFilter?.endDate ?: context.defaultEndDate
    val periodSpan = journalDaysBetween(anchorStart, anchorEnd).coerceAtLeast(1)

    val currentStudentId = session.user.linkedPersonId
        ?.removePrefix("student-")
        ?.toLongOrNull()

    val isFamilyView = session.isFamilyView()
    val children = session.user.linkedStudents
    var selectedChildId by remember(children) {
        mutableLongStateOf(children.firstOrNull()?.studentId ?: 0L)
    }
    val scopedStudentId = when (session.user.role) {
        UserRole.Student -> currentStudentId
        UserRole.Parent -> selectedChildId.takeIf { it > 0L }
        else -> null
    }

    val startDate = if (isFamilyView) {
        shiftIsoDateByDays(mondayOfIsoWeek(todayIso), rangeOffset * 7)
    } else {
        journalShiftDate(anchorStart, rangeOffset * periodSpan)
    }
    val endDate = if (isFamilyView) {
        shiftIsoDateByDays(startDate, 5)
    } else {
        journalShiftDate(anchorEnd, rangeOffset * periodSpan)
    }
    val weekMonday = if (isFamilyView) startDate else mondayOfIsoWeek(startDate)

    LaunchedEffect(session.user.role, currentStudentId, children) {
        when (session.user.role) {
            UserRole.Student -> currentStudentId?.let { studentId ->
                app.journalSql.loadStudentClassId(studentId)?.let { selectedClassId = it }
            }
            UserRole.Parent -> children.firstOrNull()?.let { selectedClassId = it.classId }
            else -> Unit
        }
    }
    LaunchedEffect(selectedChildId, session.user.role) {
        if (session.user.role == UserRole.Parent) {
            children.find { it.studentId == selectedChildId }?.let { selectedClassId = it.classId }
        }
    }

    val data = remember(refreshKey, refresh, startDate, endDate, selectedClassId, selectedSubjectId) {
        app.journalSql.loadJournal(
            classId = selectedClassId,
            subjectId = selectedSubjectId,
            startDate = startDate,
            endDate = endDate,
        )
    }
    val absences = remember(refreshKey, refresh, startDate, endDate, selectedClassId, selectedSubjectId) {
        app.journalSql.loadAbsences(
            classId = selectedClassId,
            subjectId = selectedSubjectId,
            startDate = startDate,
            endDate = endDate,
        )
    }
    val homework = remember(refreshKey, refresh, startDate, endDate, selectedClassId) {
        app.journalSql.loadHomework(
            classId = selectedClassId,
            startDate = startDate,
            endDate = endDate,
        )
    }
    val studentHomework = remember(refreshKey, refresh, startDate, endDate, selectedClassId, currentStudentId) {
        if (currentStudentId != null && session.user.role == UserRole.Student) {
            app.journalSql.loadStudentHomework(
                studentId = currentStudentId,
                classId = selectedClassId,
                startDate = startDate,
                endDate = endDate,
            )
        } else {
            emptyList()
        }
    }
    val studentDiary = remember(refreshKey, refresh, scopedStudentId, selectedClassId, weekMonday, isFamilyView) {
        if (!isFamilyView || scopedStudentId == null) null
        else app.journalSql.loadStudentDiaryWeek(
            studentId = scopedStudentId,
            classId = selectedClassId,
            weekStartDate = weekMonday,
        )
    }

    var inlineSearch by remember { mutableStateOf("") }
    val studentQuery = appliedFilter?.studentQuery.orEmpty().trim().ifBlank { inlineSearch.trim() }
    val filteredStudents = remember(data.students, studentQuery) {
        if (studentQuery.isBlank()) data.students
        else data.students.filter { it.fullName.contains(studentQuery, ignoreCase = true) }
    }
    val gradeFilteredStudents = remember(filteredStudents, appliedFilter, data) {
        val min = appliedFilter?.minGrade
        val max = appliedFilter?.maxGrade
        if (min == null && max == null) {
            filteredStudents
        } else {
            filteredStudents.filter { student ->
                data.dates.any { date ->
                    val grade = data.entries[student.id to date]?.gradeValue?.toInt()
                    grade != null && (min == null || grade >= min) && (max == null || grade <= max)
                }
            }
        }
    }
    val roleScopedStudents = remember(gradeFilteredStudents, scopedStudentId, isFamilyView) {
        if (!isFamilyView || scopedStudentId == null) gradeFilteredStudents
        else gradeFilteredStudents.filter { it.id == scopedStudentId }
    }
    val filteredAbsences = remember(absences, studentQuery) {
        if (studentQuery.isBlank()) absences
        else absences.filter { it.studentName.contains(studentQuery, ignoreCase = true) }
    }
    val roleScopedAbsences = remember(filteredAbsences, scopedStudentId, isFamilyView) {
        if (!isFamilyView || scopedStudentId == null) filteredAbsences
        else filteredAbsences.filter { it.studentId == scopedStudentId }
    }

    var gradeDialogOpen by remember { mutableStateOf(false) }
    var dialogStudentId by remember { mutableStateOf<Long?>(null) }
    var dialogDate by remember { mutableStateOf("") }
    var dialogStudentName by remember { mutableStateOf("") }
    var gradeInput by remember { mutableStateOf("") }
    var commentInput by remember { mutableStateOf("") }
    var markAbsent by remember { mutableStateOf(false) }
    var gradeError by remember { mutableStateOf<String?>(null) }

    var absenceDialogOpen by remember { mutableStateOf(false) }
    var absenceRow by remember { mutableStateOf<AbsenceRow?>(null) }
    var absenceReasonInput by remember { mutableStateOf("") }
    var absenceError by remember { mutableStateOf<String?>(null) }

    var homeworkEditOpen by remember { mutableStateOf(false) }
    var homeworkEditRow by remember { mutableStateOf<HomeworkAssignmentRow?>(null) }
    var homeworkDescriptionInput by remember { mutableStateOf("") }
    var homeworkDueDateInput by remember { mutableStateOf("") }
    var homeworkError by remember { mutableStateOf<String?>(null) }

    var homeworkAddOpen by remember { mutableStateOf(false) }
    var homeworkAddDescription by remember { mutableStateOf("") }
    var homeworkAddLessonDate by remember { mutableStateOf("") }
    var homeworkAddDueDate by remember { mutableStateOf("") }
    var homeworkAddError by remember { mutableStateOf<String?>(null) }

    var homeworkDetailOpen by remember { mutableStateOf(false) }
    var homeworkDetailRow by remember { mutableStateOf<StudentHomeworkRow?>(null) }
    var diaryDetail by remember { mutableStateOf<DiaryDetailState?>(null) }
    var exportFeedback by remember { mutableStateOf<AppFeedbackState?>(null) }

    val selectedEntry = remember(data, dialogStudentId, dialogDate) {
        dialogStudentId?.let { data.entries[it to dialogDate] }
    }

    val canEditGrades = session.user.role in setOf(UserRole.Teacher, UserRole.Admin)
    val canEditHomework = canEditGrades

    ScreenScrollColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        JournalHeader(
            context = context,
            selectedTab = selectedTab,
            canEditGrades = canEditGrades,
            showStaffActions = !isFamilyView,
            showExport = true,
            showFilter = !isFamilyView,
            onFilterClick = { filterDialogOpen = true },
            onAddGradeClick = {
                val firstStudent = filteredStudents.firstOrNull() ?: data.students.firstOrNull()
                val firstEditableDate = data.dates.firstOrNull { isLessonDateEditable(it, data.scheduledWeekdays) }
                if (firstStudent != null && firstEditableDate != null) {
                    dialogStudentId = firstStudent.id
                    dialogStudentName = firstStudent.fullName
                    dialogDate = firstEditableDate
                    gradeInput = ""
                    commentInput = ""
                    markAbsent = false
                    gradeError = null
                    gradeDialogOpen = true
                }
            },
            onAddHomeworkClick = {
                homeworkAddDescription = ""
                homeworkAddLessonDate = data.dates.lastOrNull { !isFutureDate(it) } ?: data.dates.firstOrNull().orEmpty()
                homeworkAddDueDate = journalShiftDate(homeworkAddLessonDate, 1)
                homeworkAddError = null
                homeworkAddOpen = true
            },
            onExport = {
                val exportStudents = if (isFamilyView) roleScopedStudents else gradeFilteredStudents
                val studentLabel = exportStudents.firstOrNull()?.fullName
                    ?: children.find { it.studentId == scopedStudentId }?.fullName
                val fileStem = if (isFamilyView && !studentLabel.isNullOrBlank()) {
                    "Журнал_${studentLabel.replace(" ", "_")}_${todayIsoDate().replace("-", "")}"
                } else {
                    "Журнал_${todayIsoDate().replace("-", "")}"
                }
                val table = when (selectedTab) {
                    JournalTab.Grades -> ReportTable(
                        title = buildString {
                            append("Журнал · ${data.classLabel} · ${data.subjectLabel}")
                            if (isFamilyView && !studentLabel.isNullOrBlank()) append(" · ").append(studentLabel)
                        },
                        subtitle = "$startDate — $endDate",
                        headers = buildList {
                            add("Ученик")
                            addAll(data.dates)
                        },
                        rows = exportStudents.map { student ->
                            buildList {
                                add(student.fullName)
                                data.dates.forEach { date ->
                                    val entry = data.entries[student.id to date]
                                    add(
                                        when {
                                            entry == null -> ""
                                            !entry.attendanceValue && entry.gradeValue == null -> "Н"
                                            entry.gradeValue != null -> entry.gradeValue.toString()
                                            else -> ""
                                        },
                                    )
                                }
                            }
                        },
                    )
                    JournalTab.Absences -> ReportTable(
                        title = buildString {
                            append("Пропуски · ${data.classLabel}")
                            if (isFamilyView && !studentLabel.isNullOrBlank()) append(" · ").append(studentLabel)
                        },
                        subtitle = "$startDate — $endDate",
                        headers = listOf("Ученик", "Дата", "Уроков", "Причина", "Статус"),
                        rows = roleScopedAbsences.map { row ->
                            listOf(
                                row.studentName,
                                row.dateLabel,
                                row.lessonsCount.toString(),
                                row.reason,
                                when (row.status) {
                                    AbsenceStatus.Confirmed -> "Подтверждён"
                                    AbsenceStatus.Pending -> "На рассмотрении"
                                },
                            )
                        },
                    )
                    JournalTab.Homework -> {
                        val homeworkRows = when {
                            session.user.role == UserRole.Student && currentStudentId != null -> studentHomework
                            isFamilyView && scopedStudentId != null ->
                                app.journalSql.loadStudentHomework(
                                    studentId = scopedStudentId,
                                    classId = selectedClassId,
                                    startDate = startDate,
                                    endDate = endDate,
                                )
                            else -> homework.map { row ->
                                StudentHomeworkRow(
                                    subjectId = row.subjectId,
                                    subjectName = row.subjectName,
                                    classLabel = row.classLabel,
                                    lessonDate = row.lessonDate,
                                    lessonDateLabel = row.lessonDate,
                                    dueDateHomework = row.dueDateHomework,
                                    dueDateLabel = row.dueDateLabel,
                                    description = row.description,
                                    isCompleted = false,
                                    lessonInstanceId = null,
                                )
                            }
                        }
                        ReportTable(
                            title = buildString {
                                append("Домашние задания · ${data.classLabel}")
                                if (isFamilyView && !studentLabel.isNullOrBlank()) append(" · ").append(studentLabel)
                            },
                            subtitle = "$startDate — $endDate",
                            headers = listOf("Предмет", "Дата урока", "Срок", "Задание", "Выполнено"),
                            rows = homeworkRows.map { row ->
                                listOf(
                                    row.subjectName,
                                    row.lessonDateLabel,
                                    row.dueDateLabel,
                                    row.description,
                                    if (row.isCompleted) "Да" else "Нет",
                                )
                            },
                        )
                    }
                }
                exportFeedback = exportFeedbackFromResult(
                    exportTableToExcel(table, fileStem),
                )
            },
        )

        if (session.user.role == UserRole.Parent && children.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                children.forEach { child ->
                    FilterChip(
                        selected = selectedChildId == child.studentId,
                        onClick = { selectedChildId = child.studentId },
                        label = { Text(child.fullName) },
                    )
                }
            }
        }

        if (!isFamilyView) {
            ScreenSearchField(
                value = inlineSearch,
                onValueChange = { inlineSearch = it },
                placeholder = "Поиск ученика по ФИО...",
            )
        }

        AdaptiveHorizontalRow {
            JournalTabChip("Оценки", selectedTab == JournalTab.Grades) { selectedTab = JournalTab.Grades }
            JournalTabChip("Пропуски", selectedTab == JournalTab.Absences) { selectedTab = JournalTab.Absences }
            JournalTabChip("Домашние задания", selectedTab == JournalTab.Homework) { selectedTab = JournalTab.Homework }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.filterCard),
        ) {
            val compact = LocalWindowSizeClass.current.isCompact()
            if (compact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isFamilyView) {
                        FamilyWeekNavRow(
                            weekStart = startDate,
                            weekEnd = endDate,
                            onPrev = { rangeOffset -= 1 },
                            onNext = { rangeOffset += 1 },
                        )
                    } else {
                        JournalDateNavRow(
                            startDate = startDate,
                            endDate = endDate,
                            classLabel = classOptions.firstOrNull { it.id == selectedClassId }?.label ?: "—",
                            subjectLabel = subjectOptions.firstOrNull { it.id == selectedSubjectId }?.name ?: "—",
                            onPrev = { rangeOffset -= 1 },
                            onNext = { rangeOffset += 1 },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isFamilyView) {
                        FamilyWeekNavRow(
                            weekStart = startDate,
                            weekEnd = endDate,
                            onPrev = { rangeOffset -= 1 },
                            onNext = { rangeOffset += 1 },
                        )
                    } else {
                        JournalDateNavRow(
                            startDate = startDate,
                            endDate = endDate,
                            classLabel = classOptions.firstOrNull { it.id == selectedClassId }?.label ?: "—",
                            subjectLabel = subjectOptions.firstOrNull { it.id == selectedSubjectId }?.name ?: "—",
                            onPrev = { rangeOffset -= 1 },
                            onNext = { rangeOffset += 1 },
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            JournalTab.Grades -> if (isFamilyView && studentDiary != null) {
                RussianDiaryJournalView(
                    diary = studentDiary,
                    onHomeworkClick = { day, lesson ->
                        diaryDetail = DiaryDetailState(DiaryDetailKind.Homework, day, lesson)
                    },
                    onGradeClick = { day, lesson ->
                        diaryDetail = DiaryDetailState(DiaryDetailKind.Grade, day, lesson)
                    },
                )
            } else {
                GradesJournalTable(
                    data = data,
                    students = roleScopedStudents,
                    todayIso = todayIso,
                    scheduledWeekdays = data.scheduledWeekdays,
                    onCellClick = if (canEditGrades) {
                        { studentId, studentName, date, entry ->
                            if (!isLessonDateEditable(date, data.scheduledWeekdays)) return@GradesJournalTable
                            dialogStudentId = studentId
                            dialogStudentName = studentName
                            dialogDate = date
                            gradeInput = entry?.gradeValue?.toString().orEmpty()
                            commentInput = entry?.gradeComment.orEmpty()
                            markAbsent = entry != null && !entry.attendanceValue && entry.gradeValue == null
                            gradeError = null
                            gradeDialogOpen = true
                        }
                    } else {
                        { _, _, _, _ -> }
                    },
                )
            }
            JournalTab.Absences -> AbsencesJournalTable(
                rows = roleScopedAbsences,
                onRowClick = { row ->
                    val isOwnAbsence = scopedStudentId == row.studentId
                    val isParentChild = session.user.role == UserRole.Parent &&
                        row.studentId in session.linkedStudentIds()
                    when {
                        session.user.role == UserRole.Student && isOwnAbsence -> {
                            absenceRow = row
                            absenceReasonInput = if (row.reasonType == AbsenceReasonType.Unexcused) "" else row.reason
                            absenceError = null
                            absenceDialogOpen = true
                        }
                        session.user.role == UserRole.Parent && isParentChild && row.status == AbsenceStatus.Pending -> {
                            absenceRow = row
                            absenceReasonInput = row.reason
                            absenceError = null
                            absenceDialogOpen = true
                        }
                        canEditGrades -> {
                            absenceRow = row
                            absenceReasonInput = row.reason
                            absenceError = null
                            absenceDialogOpen = true
                        }
                    }
                },
            )
            JournalTab.Homework -> if (session.user.role == UserRole.Student && currentStudentId != null) {
                StudentHomeworkList(
                    rows = studentHomework,
                    onToggleComplete = { row, completed ->
                        runCatching {
                            app.journalSql.setStudentHomeworkCompleted(
                                studentId = currentStudentId,
                                classId = selectedClassId,
                                subjectId = row.subjectId,
                                lessonDate = row.lessonDate,
                                description = row.description,
                                completed = completed,
                            )
                        }.onSuccess {
                            refresh += 1
                            onMutated()
                        }
                    },
                    onShowDetails = { row ->
                        homeworkDetailRow = row
                        homeworkDetailOpen = true
                    },
                )
            } else {
                HomeworkJournalList(
                    rows = homework,
                    canEdit = canEditHomework,
                    onEdit = { row ->
                        homeworkEditRow = row
                        homeworkDescriptionInput = row.description
                        homeworkDueDateInput = row.dueDateHomework ?: row.lessonDate
                        homeworkError = null
                        homeworkEditOpen = true
                    },
                    onDelete = { row ->
                        runCatching {
                            app.journalSql.deleteHomeworkAssignment(
                                classId = selectedClassId,
                                subjectId = row.subjectId,
                                lessonDate = row.lessonDate,
                                description = row.description,
                            )
                        }.onSuccess {
                            refresh += 1
                            onMutated()
                        }
                    },
                )
            }
        }
    }

    if (filterDialogOpen) {
        JournalFilterDialog(
            app = app,
            initial = JournalFilter(
                startDate = anchorStart,
                endDate = anchorEnd,
                classId = selectedClassId,
                subjectId = selectedSubjectId,
                studentQuery = appliedFilter?.studentQuery.orEmpty(),
                minGrade = appliedFilter?.minGrade,
                maxGrade = appliedFilter?.maxGrade,
            ),
            classOptions = classOptions,
            lockClassId = if (isFamilyView) selectedClassId else null,
            showGradeFilters = selectedTab == JournalTab.Grades,
            onDismiss = { filterDialogOpen = false },
            onApply = { filter ->
                appliedFilter = filter
                selectedClassId = filter.classId
                selectedSubjectId = filter.subjectId
                rangeOffset = 0
                filterDialogOpen = false
            },
            onReset = {
                appliedFilter = null
                selectedClassId = context.classId
                selectedSubjectId = context.subjectId
                rangeOffset = 0
                filterDialogOpen = false
            },
        )
    }

    if (gradeDialogOpen) {
        AlertDialog(
            onDismissRequest = { gradeDialogOpen = false },
            title = { Text(if (markAbsent) "Отметка отсутствия" else "Изменение оценки") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$dialogStudentName · ${formatJournalDateRu(dialogDate)}")
                    AdaptiveHorizontalRow {
                        FilterChip(
                            selected = !markAbsent,
                            onClick = {
                                markAbsent = false
                                gradeError = null
                            },
                            label = { Text("Оценка") },
                        )
                        FilterChip(
                            selected = markAbsent,
                            onClick = {
                                markAbsent = true
                                gradeInput = ""
                                gradeError = null
                            },
                            label = { Text("Н — отсутствие") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFFE8CC),
                                selectedLabelColor = Color(0xFF9A5B00),
                            ),
                        )
                    }
                    if (!markAbsent) {
                        OutlinedTextField(
                            value = gradeInput,
                            onValueChange = {
                                gradeInput = it.filter(Char::isDigit).take(1)
                                gradeError = null
                            },
                            label = { Text("Оценка (2–5)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = gradeError != null,
                            supportingText = gradeError?.let { { Text(it) } },
                        )
                    } else {
                        Text(
                            "Ученик будет отмечен как отсутствующий. Пропуск появится во вкладке «Пропуски», в посещаемости — отсутствие.",
                            color = Color(0xFF5B6B82),
                            fontSize = 13.sp,
                        )
                    }
                    OutlinedTextField(
                        value = commentInput,
                        onValueChange = { commentInput = it },
                        label = { Text(if (markAbsent) "Комментарий (необязательно)" else "Комментарий") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sid = dialogStudentId ?: return@Button
                        val dateError = app.journalSql.validateLessonDate(selectedClassId, selectedSubjectId, dialogDate)
                        if (dateError != null) {
                            gradeError = dateError
                            return@Button
                        }
                        if (markAbsent) {
                            runCatching {
                                app.journalSql.markJournalAbsence(
                                    classId = selectedClassId,
                                    subjectId = selectedSubjectId,
                                    studentId = sid,
                                    date = dialogDate,
                                    comment = commentInput.ifBlank { null },
                                )
                            }.onSuccess {
                                refresh += 1
                                gradeDialogOpen = false
                                onMutated()
                            }.onFailure {
                                gradeError = it.message ?: "Не удалось сохранить"
                            }
                            return@Button
                        }
                        if (gradeInput.isNotBlank()) {
                            val error = app.journalSql.validateGrade(gradeInput)
                            if (error != null) {
                                gradeError = error
                                return@Button
                            }
                        }
                        app.journalSql.upsertJournalEntry(
                            classId = selectedClassId,
                            subjectId = selectedSubjectId,
                            studentId = sid,
                            date = dialogDate,
                            grade = gradeInput.toLongOrNull(),
                            attendance = true,
                            comment = commentInput.ifBlank { null },
                            homework = selectedEntry?.homework,
                        )
                        refresh += 1
                        gradeDialogOpen = false
                        onMutated()
                    },
                ) { Text("Сохранить") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedEntry != null) {
                        TextButton(
                            onClick = {
                                app.journalSql.deleteJournalEntry(selectedEntry.id)
                                refresh += 1
                                gradeDialogOpen = false
                                onMutated()
                            },
                        ) { Text("Удалить") }
                    }
                    TextButton(onClick = { gradeDialogOpen = false }) { Text("Отмена") }
                }
            },
        )
    }

    if (absenceDialogOpen) {
        val row = absenceRow
        val isStudentOwn = row != null && currentStudentId == row.studentId && session.user.role == UserRole.Student
        val isParentConfirm = row != null && session.user.role == UserRole.Parent && row.status == AbsenceStatus.Pending
        val isStaff = canEditGrades

        AlertDialog(
            onDismissRequest = { absenceDialogOpen = false },
            title = {
                Text(
                    when {
                        isStudentOwn -> "Причина пропуска"
                        isParentConfirm -> "Подтверждение пропуска"
                        else -> "Пропуск"
                    },
                )
            },
            text = {
                if (row == null) return@AlertDialog
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${row.studentName} · ${row.dateLabel}")
                    if (isStudentOwn || isStaff) {
                        OutlinedTextField(
                            value = absenceReasonInput,
                            onValueChange = {
                                absenceReasonInput = it
                                absenceError = null
                            },
                            label = { Text("Причина пропуска") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            isError = absenceError != null,
                            supportingText = absenceError?.let { { Text(it) } },
                        )
                    } else {
                        Text("Причина: ${row.reason}", color = Color(0xFF5B6B82))
                    }
                }
            },
            confirmButton = {
                when {
                    isStudentOwn || (isStaff && !isParentConfirm) -> {
                        Button(
                            onClick = {
                                val rowData = absenceRow ?: return@Button
                                if (absenceReasonInput.trim().isBlank()) {
                                    absenceError = "Укажите причину пропуска"
                                    return@Button
                                }
                                runCatching {
                                    app.journalSql.updateAbsenceReason(
                                        studentId = rowData.studentId,
                                        lessonDate = rowData.lessonDate,
                                        reason = absenceReasonInput,
                                    )
                                }.onSuccess {
                                    refresh += 1
                                    absenceDialogOpen = false
                                    onMutated()
                                }.onFailure {
                                    absenceError = it.message ?: "Не удалось сохранить"
                                }
                            },
                        ) { Text("Сохранить") }
                    }
                    isParentConfirm -> {
                        Button(
                            onClick = {
                                val rowData = absenceRow ?: return@Button
                                app.journalSql.confirmAbsence(rowData.studentId, rowData.lessonDate)
                                refresh += 1
                                absenceDialogOpen = false
                                onMutated()
                            },
                        ) { Text("Подтвердить") }
                    }
                    else -> {
                        Button(onClick = { absenceDialogOpen = false }) { Text("Закрыть") }
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isParentConfirm) {
                        TextButton(
                            onClick = {
                                val rowData = absenceRow ?: return@TextButton
                                app.journalSql.rejectAbsence(rowData.studentId, rowData.lessonDate)
                                refresh += 1
                                absenceDialogOpen = false
                                onMutated()
                            },
                        ) { Text("Отклонить") }
                    }
                    if (!isParentConfirm || isStaff) {
                        TextButton(onClick = { absenceDialogOpen = false }) { Text("Отмена") }
                    }
                }
            },
        )
    }

    if (homeworkEditOpen) {
        val row = homeworkEditRow
        AlertDialog(
            onDismissRequest = { homeworkEditOpen = false },
            title = { Text("Редактирование задания") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (row != null) {
                        Text("${row.subjectName} · ${row.classLabel}")
                    }
                    OutlinedTextField(
                        value = homeworkDescriptionInput,
                        onValueChange = {
                            homeworkDescriptionInput = it
                            homeworkError = null
                        },
                        label = { Text("Описание") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        isError = homeworkError != null,
                        supportingText = homeworkError?.let { { Text(it) } },
                    )
                    AppDatePickerField(
                        label = "Срок",
                        isoDate = homeworkDueDateInput.ifBlank { todayIsoDate() },
                        minDate = row?.lessonDate,
                        onDateChange = { homeworkDueDateInput = it },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rowData = homeworkEditRow ?: return@Button
                        validateDateRange(rowData.lessonDate, homeworkDueDateInput, "урока", "сдачи")?.let {
                            homeworkError = it
                            return@Button
                        }
                        runCatching {
                            app.journalSql.updateHomeworkAssignment(
                                classId = selectedClassId,
                                subjectId = rowData.subjectId,
                                lessonDate = rowData.lessonDate,
                                oldDescription = rowData.description,
                                newDescription = homeworkDescriptionInput,
                                newDueDate = homeworkDueDateInput.ifBlank { null },
                            )
                        }.onSuccess {
                            refresh += 1
                            homeworkEditOpen = false
                            onMutated()
                        }.onFailure {
                            homeworkError = it.message ?: "Не удалось сохранить"
                        }
                    },
                ) { Text("Сохранить") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val rowData = homeworkEditRow ?: return@TextButton
                            runCatching {
                                app.journalSql.deleteHomeworkAssignment(
                                    classId = selectedClassId,
                                    subjectId = rowData.subjectId,
                                    lessonDate = rowData.lessonDate,
                                    description = rowData.description,
                                )
                            }.onSuccess {
                                refresh += 1
                                homeworkEditOpen = false
                                onMutated()
                            }.onFailure {
                                homeworkError = it.message ?: "Не удалось удалить"
                            }
                        },
                    ) { Text("Удалить") }
                    TextButton(onClick = { homeworkEditOpen = false }) { Text("Отмена") }
                }
            },
        )
    }

    if (homeworkAddOpen) {
        AlertDialog(
            onDismissRequest = { homeworkAddOpen = false },
            title = { Text("Новое домашнее задание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${subjectOptions.firstOrNull { it.id == selectedSubjectId }?.name ?: "—"} · " +
                            "${classOptions.firstOrNull { it.id == selectedClassId }?.label ?: "—"}",
                    )
                    OutlinedTextField(
                        value = homeworkAddDescription,
                        onValueChange = {
                            homeworkAddDescription = it
                            homeworkAddError = null
                        },
                        label = { Text("Описание задания") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        isError = homeworkAddError != null,
                        supportingText = homeworkAddError?.let { { Text(it) } },
                    )
                    AppDatePickerField(
                        label = "Дата урока",
                        isoDate = homeworkAddLessonDate.ifBlank { todayIso },
                        onDateChange = { homeworkAddLessonDate = it },
                    )
                    AppDatePickerField(
                        label = "Срок сдачи",
                        isoDate = homeworkAddDueDate.ifBlank { journalShiftDate(homeworkAddLessonDate.ifBlank { todayIso }, 1) },
                        minDate = homeworkAddLessonDate.ifBlank { todayIso },
                        onDateChange = { homeworkAddDueDate = it },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lessonDate = homeworkAddLessonDate.ifBlank { todayIso }
                        val dueDate = homeworkAddDueDate.ifBlank { journalShiftDate(lessonDate, 1) }
                        validateDateRange(lessonDate, dueDate, "урока", "сдачи")?.let {
                            homeworkAddError = it
                            return@Button
                        }
                        runCatching {
                            app.journalSql.createHomeworkAssignment(
                                classId = selectedClassId,
                                subjectId = selectedSubjectId,
                                lessonDate = lessonDate,
                                description = homeworkAddDescription,
                                dueDate = dueDate,
                            )
                        }.onSuccess {
                            refresh += 1
                            homeworkAddOpen = false
                            onMutated()
                        }.onFailure {
                            homeworkAddError = it.message ?: "Не удалось сохранить"
                        }
                    },
                ) { Text("Добавить") }
            },
            dismissButton = {
                TextButton(onClick = { homeworkAddOpen = false }) { Text("Отмена") }
            },
        )
    }

    if (homeworkDetailOpen) {
        val row = homeworkDetailRow
        if (row != null) {
            AlertDialog(
                onDismissRequest = { homeworkDetailOpen = false },
                title = { Text(row.subjectName) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Класс: ${row.classLabel}", fontSize = 14.sp, color = Color(0xFF5B6B82))
                        Text("Дата урока: ${row.lessonDateLabel}", fontSize = 14.sp, color = Color(0xFF5B6B82))
                        Text("Срок сдачи: ${row.dueDateLabel}", fontSize = 14.sp, color = Color(0xFF5B6B82))
                        HorizontalDivider()
                        Text("Задание", fontWeight = FontWeight.SemiBold)
                        Text(row.description, fontSize = 14.sp)
                        Text(
                            if (row.isCompleted) "Статус: выполнено ✓" else "Статус: не выполнено",
                            color = if (row.isCompleted) Color(0xFF1F9D55) else Color(0xFF8A97A8),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { homeworkDetailOpen = false }) { Text("Закрыть") }
                },
            )
        }
    }

    diaryDetail?.let { detail ->
        StudentDiaryDetailDialog(
            detail = detail,
            onDismiss = { diaryDetail = null },
        )
    }

    AppFeedbackDialog(feedback = exportFeedback, onDismiss = { exportFeedback = null })
}

@Composable
private fun JournalHeader(
    context: JournalContext,
    selectedTab: JournalTab,
    canEditGrades: Boolean,
    showStaffActions: Boolean = true,
    showExport: Boolean = true,
    showFilter: Boolean = true,
    onFilterClick: () -> Unit,
    onAddGradeClick: () -> Unit,
    onAddHomeworkClick: () -> Unit,
    onExport: () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    val titleBlock: @Composable () -> Unit = {
        Column(modifier = Modifier.widthIn(min = 180.dp)) {
            Text(
                "Электронный журнал",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(context.academicYearLabel)
                    context.periodLabel?.let { append(" · ").append(it) }
                },
                color = Color(0xFF6B7A90),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val actions: @Composable () -> Unit = {
        AdaptiveHorizontalRow {
            if (showFilter) {
                OutlinedButton(onClick = onFilterClick) { Text("Фильтр") }
            }
            if (showExport) {
                ScreenExcelExportButton(onClick = onExport)
            }
            if (showStaffActions) {
                if (canEditGrades && selectedTab == JournalTab.Grades) {
                    Button(onClick = onAddGradeClick) { Text("+ Добавить") }
                }
                if (canEditGrades && selectedTab == JournalTab.Homework) {
                    Button(onClick = onAddHomeworkClick) { Text("+ Добавить ДЗ") }
                }
            }
        }
    }

    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            titleBlock()
            actions()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f, fill = false)) { titleBlock() }
            actions()
        }
    }
}

@Composable
private fun FamilyWeekNavRow(
    weekStart: String,
    weekEnd: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DateNavButton("‹", onClick = onPrev)
        Text(
            "${formatJournalDateRu(weekStart)} — ${formatJournalDateRu(weekEnd)}",
            modifier = Modifier.padding(horizontal = 12.dp),
            fontWeight = FontWeight.Medium,
        )
        DateNavButton("›", onClick = onNext)
    }
}

@Composable
private fun StudentDiaryDetailDialog(
    detail: DiaryDetailState,
    onDismiss: () -> Unit,
) {
    val lesson = detail.lesson
    val day = detail.day
    val dueDateLabel = formatDateRu(lesson.dueDateHomework ?: day.date)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (detail.kind) {
                    DiaryDetailKind.Homework -> "Домашнее задание"
                    DiaryDetailKind.Grade -> if (lesson.isAbsent) "Пропуск" else "Оценка"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(lesson.subjectName, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    "${day.weekdayLabel} · ${day.dateLabel} · урок ${lesson.lessonNumber}",
                    fontSize = 14.sp,
                    color = Color(0xFF5B6B82),
                )
                if (lesson.teacherInitials.isNotBlank()) {
                    Text("Учитель: ${lesson.teacherInitials}", fontSize = 14.sp, color = Color(0xFF5B6B82))
                }
                HorizontalDivider()
                when (detail.kind) {
                    DiaryDetailKind.Homework -> {
                        Text("Срок сдачи: $dueDateLabel", fontSize = 14.sp, color = Color(0xFF5B6B82))
                        Text("Задание", fontWeight = FontWeight.SemiBold)
                        Text(lesson.homework, fontSize = 14.sp)
                        if (lesson.isHomeworkCompleted) {
                            Text(
                                "Статус: выполнено ✓",
                                color = Color(0xFF1F9D55),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    DiaryDetailKind.Grade -> {
                        when {
                            lesson.isAbsent -> {
                                Text("Отметка: Н (отсутствовал)", fontWeight = FontWeight.Medium)
                                lesson.gradeComment?.takeIf { it.isNotBlank() }?.let { comment ->
                                    Text("Комментарий", fontWeight = FontWeight.SemiBold)
                                    Text(comment, fontSize = 14.sp)
                                }
                            }
                            lesson.gradeValue != null -> {
                                Text("Оценка: ${lesson.gradeValue}", fontWeight = FontWeight.Medium, fontSize = 16.sp)
                                lesson.gradeComment?.takeIf { it.isNotBlank() }?.let { comment ->
                                    Text("Комментарий", fontWeight = FontWeight.SemiBold)
                                    Text(comment, fontSize = 14.sp)
                                }
                            }
                            else -> {
                                Text(lesson.gradeDisplay, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

@Composable
private fun JournalDateNavRow(
    startDate: String,
    endDate: String,
    classLabel: String,
    subjectLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val compact = LocalWindowSizeClass.current.isCompact()
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateNavButton("‹", onClick = onPrev)
                Text(
                    "${formatJournalDateRu(startDate)} — ${formatJournalDateRu(endDate)}",
                    fontWeight = FontWeight.Medium,
                )
                DateNavButton("›", onClick = onNext)
            }
            Text(
                "Класс: $classLabel  ·  Предмет: $subjectLabel",
                color = Color(0xFF5B6B82),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateNavButton("‹", onClick = onPrev)
                Text(
                    "${formatJournalDateRu(startDate)} — ${formatJournalDateRu(endDate)}",
                    fontWeight = FontWeight.Medium,
                )
                DateNavButton("›", onClick = onNext)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text("Класс: ", color = Color(0xFF8A97A8), style = MaterialTheme.typography.bodyMedium)
                Text(classLabel, color = Color(0xFF2F6FED), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text("  ·  ", color = Color(0xFF8A97A8), style = MaterialTheme.typography.bodyMedium)
                Text("Предмет: ", color = Color(0xFF8A97A8), style = MaterialTheme.typography.bodyMedium)
                Text(subjectLabel, color = Color(0xFF2F6FED), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalExposedDropdown(
    label: String,
    selectedLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    menuContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            menuContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalFilterDialog(
    app: SchoolApp,
    initial: JournalFilter,
    classOptions: List<JournalClassOption>,
    lockClassId: Long? = null,
    showGradeFilters: Boolean,
    onDismiss: () -> Unit,
    onApply: (JournalFilter) -> Unit,
    onReset: () -> Unit,
) {
    var startDate by remember { mutableStateOf(initial.startDate) }
    var endDate by remember { mutableStateOf(initial.endDate) }
    var classId by remember { mutableLongStateOf(lockClassId ?: initial.classId) }
    var subjectId by remember { mutableLongStateOf(initial.subjectId) }
    var studentQuery by remember { mutableStateOf(initial.studentQuery) }
    var minGrade by remember { mutableStateOf(initial.minGrade?.toString().orEmpty()) }
    var maxGrade by remember { mutableStateOf(initial.maxGrade?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val subjectOptions = remember(classId) { app.journalSql.loadSubjectOptions(classId) }
    LaunchedEffect(classId, subjectOptions) {
        if (subjectOptions.none { it.id == subjectId }) {
            subjectOptions.firstOrNull()?.let { subjectId = it.id }
        }
    }

    var classExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }

    val classLabel = classOptions.firstOrNull { it.id == classId }?.label ?: "—"
    val subjectLabel = subjectOptions.firstOrNull { it.id == subjectId }?.name ?: "—"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Фильтр журнала") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppDatePickerField(
                    label = "Дата с",
                    isoDate = startDate,
                    onDateChange = { startDate = it },
                )
                AppDatePickerField(
                    label = "Дата по",
                    isoDate = endDate,
                    onDateChange = { endDate = it },
                )
                if (lockClassId == null) {
                    AppFilterableDropdown(
                        label = "Класс",
                        selectedLabel = classLabel,
                        options = classOptions.map { it.label },
                        onItemSelected = { index ->
                            val option = classOptions[index]
                            classId = option.id
                            val subjects = app.journalSql.loadSubjectOptions(option.id)
                            subjectId = subjects.firstOrNull()?.id ?: subjectId
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = classLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Класс") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                AppFilterableDropdown(
                    label = "Предмет",
                    selectedLabel = subjectLabel,
                    options = subjectOptions.map { it.name },
                    onItemSelected = { index -> subjectId = subjectOptions[index].id },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = studentQuery,
                    onValueChange = { studentQuery = it },
                    label = { Text("Ученик (поиск по ФИО)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (showGradeFilters) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minGrade,
                            onValueChange = { minGrade = it.filter(Char::isDigit).take(1) },
                            label = { Text("Оценка от") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = maxGrade,
                            onValueChange = { maxGrade = it.filter(Char::isDigit).take(1) },
                            label = { Text("Оценка до") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                    }
                }
                error?.let { Text(it, color = Color(0xFFE25555), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (startDate > endDate) {
                        error = "Дата «По» не может быть раньше даты «С»"
                        return@Button
                    }
                    val min = minGrade.toIntOrNull()
                    val max = maxGrade.toIntOrNull()
                    if (min != null && min !in 2..5) {
                        error = "Минимальная оценка: от 2 до 5"
                        return@Button
                    }
                    if (max != null && max !in 2..5) {
                        error = "Максимальная оценка: от 2 до 5"
                        return@Button
                    }
                    if (min != null && max != null && min > max) {
                        error = "Диапазон оценок указан неверно"
                        return@Button
                    }
                    onApply(
                        JournalFilter(
                            startDate = startDate,
                            endDate = endDate,
                            classId = classId,
                            subjectId = subjectId,
                            studentQuery = studentQuery.trim(),
                            minGrade = min,
                            maxGrade = max,
                        ),
                    )
                },
            ) { Text("Применить") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onReset) { Text("Сбросить") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        },
    )
}

@Composable
private fun JournalTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Color(0xFF2F6FED),
            selectedLabelColor = Color.White,
        ),
    )
}

@Composable
private fun DateNavButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(1.dp, Color(0xFFD8E2EE), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 18.sp, color = Color(0xFF5B6B82))
    }
}

@Composable
private fun GradesJournalTable(
    data: JournalViewData,
    students: List<JournalStudent>,
    todayIso: String,
    scheduledWeekdays: Set<Int>,
    onCellClick: (Long, String, String, JournalEntry?) -> Unit,
) {
    val palette = LocalAppPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ученик", modifier = Modifier.width(220.dp), fontWeight = FontWeight.SemiBold, color = palette.textMuted)
                data.dates.forEach { date ->
                    Column(
                        modifier = Modifier.width(58.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(date.takeLast(5), fontWeight = FontWeight.SemiBold, color = palette.textMuted, fontSize = 12.sp)
                        Text(weekdayShort(date), color = palette.textMuted.copy(alpha = 0.85f), fontSize = 11.sp)
                    }
                }
                Text("Среднее", modifier = Modifier.width(72.dp), fontWeight = FontWeight.SemiBold, color = palette.textMuted)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = palette.border)
            if (students.isEmpty()) {
                Text("Нет учеников по выбранному фильтру", color = palette.textMuted, modifier = Modifier.padding(vertical = 12.dp))
            }
            students.forEach { student ->
                val studentEntries = data.dates.mapNotNull { date -> data.entries[student.id to date] }
                val grades = studentEntries.mapNotNull { it.gradeValue?.toInt() }
                val avg = grades.average().takeIf { !it.isNaN() }
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(student.fullName, modifier = Modifier.width(220.dp), color = palette.textPrimary)
                    data.dates.forEach { date ->
                        val entry = data.entries[student.id to date]
                        val grade = entry?.gradeValue?.toInt()
                        val absent = entry != null && !entry.attendanceValue
                        val isFuture = date > todayIso
                        val isScheduled = isoWeekdayMonFirst(date) in scheduledWeekdays
                        val isEditable = !isFuture && isScheduled
                        val display = when {
                            isFuture -> "·"
                            absent -> "н"
                            grade != null -> grade.toString()
                            else -> "—"
                        }
                        val bg = when {
                            isFuture || !isScheduled -> Color(0xFFF0F2F5)
                            absent -> Color(0xFFFFE8CC)
                            grade == 5 -> Color(0xFFDDF6E6)
                            grade == 4 -> Color(0xFFDFF0FF)
                            grade == 3 -> Color(0xFFFFF3D6)
                            grade == 2 -> Color(0xFFFFE1E1)
                            else -> Color(0xFFF3F5F8)
                        }
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .padding(horizontal = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .then(
                                    if (isEditable) {
                                        Modifier.clickable { onCellClick(student.id, student.fullName, date, entry) }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                display,
                                fontWeight = FontWeight.Medium,
                                color = when {
                                    isFuture || !isScheduled -> palette.onPaperMuted.copy(alpha = 0.55f)
                                    absent -> Color(0xFF9A5B00)
                                    else -> palette.onPaper
                                },
                            )
                        }
                    }
                    Text(
                        if (avg == null) "—" else formatAverage(avg),
                        modifier = Modifier.width(72.dp),
                        color = averageColor(avg),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsencesJournalTable(
    rows: List<AbsenceRow>,
    onRowClick: (AbsenceRow) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                AbsenceHeaderCell("Ученик", Modifier.weight(1.4f))
                AbsenceHeaderCell("Дата", Modifier.weight(0.8f))
                AbsenceHeaderCell("Уроков", Modifier.weight(0.5f), TextAlign.Center)
                AbsenceHeaderCell("Причина", Modifier.weight(1.1f))
                AbsenceHeaderCell("Статус", Modifier.weight(1f))
            }
            if (rows.isEmpty()) {
                Text("Пропуски за выбранный период не найдены", color = Color(0xFF8A97A8), modifier = Modifier.padding(vertical = 12.dp))
            }
            rows.forEach { row ->
                HorizontalDivider(color = Color(0xFFEEF2F7))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRowClick(row) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.studentName, modifier = Modifier.weight(1.4f), fontWeight = FontWeight.Medium)
                    Text(row.dateLabel, modifier = Modifier.weight(0.8f), color = Color(0xFF5B6B82))
                    Text(
                        row.lessonsCount.toString(),
                        modifier = Modifier.weight(0.5f),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(modifier = Modifier.weight(1.1f)) {
                        AbsenceReasonBadge(row.reason, row.reasonType)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AbsenceStatusBadge(row.status)
                    }
                }
            }
        }
    }
}

@Composable
private fun AbsenceHeaderCell(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(text, modifier = modifier, color = Color(0xFF8A97A8), fontSize = 13.sp, textAlign = align)
}

@Composable
private fun AbsenceReasonBadge(reason: String, type: AbsenceReasonType) {
    val (bg, fg) = when (type) {
        AbsenceReasonType.Illness -> Color(0xFFE8F8EE) to Color(0xFF1F9D55)
        AbsenceReasonType.Family -> Color(0xFFE8F1FF) to Color(0xFF2F6FED)
        AbsenceReasonType.Unexcused -> Color(0xFFFDECEC) to Color(0xFFE25555)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(reason, color = fg, fontSize = 13.sp)
    }
}

@Composable
private fun AbsenceStatusBadge(status: AbsenceStatus) {
    val (icon, text, color) = when (status) {
        AbsenceStatus.Confirmed -> Triple("✓", "Подтверждён", Color(0xFF1F9D55))
        AbsenceStatus.Pending -> Triple("⏱", "Ожидает", Color(0xFFF0A500))
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(icon, color = color, fontWeight = FontWeight.Bold)
        Text(text, color = color, fontSize = 14.sp)
    }
}

@Composable
private fun StudentHomeworkList(
    rows: List<StudentHomeworkRow>,
    onToggleComplete: (StudentHomeworkRow, Boolean) -> Unit,
    onShowDetails: (StudentHomeworkRow) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (rows.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
            ) {
                Text(
                    "Домашние задания за выбранный период не назначены.",
                    modifier = Modifier.padding(20.dp),
                    color = Color(0xFF5B6B82),
                )
            }
        } else {
            rows.forEach { row ->
                StudentHomeworkCard(row, onToggleComplete, onShowDetails)
            }
        }
    }
}

@Composable
private fun StudentHomeworkCard(
    row: StudentHomeworkRow,
    onToggleComplete: (StudentHomeworkRow, Boolean) -> Unit,
    onShowDetails: (StudentHomeworkRow) -> Unit,
) {
    val isOverdue = !row.isCompleted && row.dueDateHomework != null && row.dueDateHomework < todayIsoDate()
    val statusColor = when {
        row.isCompleted -> Color(0xFF1F9D55)
        isOverdue -> Color(0xFFE25555)
        else -> Color(0xFF2F6FED)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                checked = row.isCompleted,
                onCheckedChange = { onToggleComplete(row, it) },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onShowDetails(row) },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(row.subjectName, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        "Срок: ${row.dueDateLabel}",
                        color = if (isOverdue) Color(0xFFE25555) else Color(0xFF8A97A8),
                        fontSize = 13.sp,
                    )
                }
                Text(
                    row.description,
                    color = Color(0xFF5B6B82),
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        row.isCompleted -> "Выполнено"
                        isOverdue -> "Просрочено"
                        else -> "К выполнению"
                    },
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text("›", color = Color(0xFF8A97A8), fontSize = 20.sp, modifier = Modifier.clickable { onShowDetails(row) })
        }
    }
}

@Composable
private fun HomeworkJournalList(
    rows: List<HomeworkAssignmentRow>,
    canEdit: Boolean,
    onEdit: (HomeworkAssignmentRow) -> Unit,
    onDelete: (HomeworkAssignmentRow) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (rows.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = LocalAppPalette.current.surface),
            ) {
                Text(
                    "Домашние задания за выбранный период не назначены.",
                    modifier = Modifier.padding(20.dp),
                    color = Color(0xFF5B6B82),
                )
            }
        } else {
            rows.forEach { row ->
                HomeworkAssignmentCard(row, canEdit, onEdit, onDelete)
            }
        }
    }
}

@Composable
private fun HomeworkAssignmentCard(
    row: HomeworkAssignmentRow,
    canEdit: Boolean,
    onEdit: (HomeworkAssignmentRow) -> Unit,
    onDelete: (HomeworkAssignmentRow) -> Unit,
) {
    val palette = LocalAppPalette.current
    val compact = LocalWindowSizeClass.current.isCompact()
    val progress = if (row.totalCount == 0) 0f else row.completedCount.toFloat() / row.totalCount
    val percent = (progress * 100).toInt()
    val isComplete = row.completedCount >= row.totalCount && row.totalCount > 0
    val progressColor = if (isComplete) palette.accentGreen else palette.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.paperHeaderBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("📄", fontSize = 20.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            row.subjectName,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.paperHeaderBackground)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                row.classLabel,
                                color = palette.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Text(
                        "Срок: ${row.dueDateLabel}",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                    Text(
                        row.description,
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            if (compact) {
                HomeworkProgressBlock(
                    row = row,
                    progress = progress,
                    percent = percent,
                    progressColor = progressColor,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (canEdit) {
                    HomeworkEditActions(onEdit = { onEdit(row) }, onDelete = { onDelete(row) }, palette = palette)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeworkProgressBlock(
                        row = row,
                        progress = progress,
                        percent = percent,
                        progressColor = progressColor,
                        palette = palette,
                        modifier = Modifier.widthIn(max = 220.dp),
                    )
                    if (canEdit) {
                        HomeworkEditActions(onEdit = { onEdit(row) }, onDelete = { onDelete(row) }, palette = palette)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkProgressBlock(
    row: HomeworkAssignmentRow,
    progress: Float,
    percent: Int,
    progressColor: Color,
    palette: AppPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "Выполнено: ${row.completedCount}/${row.totalCount}",
            color = palette.textMuted,
            fontSize = 12.sp,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.divider),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(progressColor),
            )
        }
        Text(
            "$percent%",
            color = progressColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HomeworkEditActions(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    palette: AppPalette,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            Text("✎", color = palette.primary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, palette.accentRed.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Text("✕", color = palette.accentRed, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

private fun journalDaysBetween(startIso: String, endIso: String): Int {
    val start = startIso.split("-").map { it.toInt() }
    val end = endIso.split("-").map { it.toInt() }
    var days = 0
    var current = journalIsoDate(start[0], start[1], start[2])
    val endDate = journalIsoDate(end[0], end[1], end[2])
    while (current < endDate) {
        current = journalShiftDate(current, 1)
        days++
    }
    return days
}

private fun journalDaysInMonth(year: Int, month: Int): Int {
    val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    if (month == 2 && year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) return 29
    return monthDays.getOrElse(month - 1) { 31 }
}

private fun formatJournalDateRu(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val months = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )
    val day = parts[2].trimStart('0').ifEmpty { "0" }
    val month = months.getOrNull(parts[1].toInt() - 1) ?: parts[1]
    val year = if (parts[0] == "2026") "" else " ${parts[0]}"
    return "$day $month$year".trim()
}

private fun journalShiftDate(isoDate: String, days: Int): String {
    val parts = isoDate.split("-").map { it.toInt() }
    var y = parts[0]
    var m = parts[1]
    var d = parts[2] + days
    val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    while (d > monthDays[m - 1]) {
        d -= monthDays[m - 1]
        m += 1
        if (m > 12) { m = 1; y += 1 }
    }
    while (d < 1) {
        m -= 1
        if (m < 1) { m = 12; y -= 1 }
        d += monthDays[m - 1]
    }
    return journalIsoDate(y, m, d)
}

private fun journalIsoDate(year: Int, month: Int, day: Int): String =
    "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

private fun weekdayShort(isoDate: String): String {
    val days = listOf("вс", "пн", "вт", "ср", "чт", "пт", "сб")
    val parts = isoDate.split("-").map { it.toInt() }
    val y = parts[0]
    val m = parts[1]
    val d = parts[2]
    val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
    val adjustedY = if (m < 3) y - 1 else y
    val w = (adjustedY + adjustedY / 4 - adjustedY / 100 + adjustedY / 400 + t[m - 1] + d) % 7
    return days[w]
}

private fun averageColor(avg: Double?): Color = when {
    avg == null -> Color(0xFF5B6B82)
    avg < 3.5 -> Color(0xFFE25555)
    avg < 4.5 -> Color(0xFF2F6FED)
    else -> Color(0xFF1F9D55)
}

private fun formatAverage(value: Double): String = (round(value * 10.0) / 10.0).toString()
