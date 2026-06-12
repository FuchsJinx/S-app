package com.example.s_app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.round

@Composable
@Preview
fun App() {
    val schoolApp = remember { SchoolApp.createDemo() }
    var session by remember { mutableStateOf<Session?>(null) }
    var selectedModule by remember { mutableStateOf(ModuleKey.Schedule) }
    var refreshKey by remember { mutableStateOf(0) }
    var syncStatus by remember { mutableStateOf(schoolApp.sync.status()) }

    MaterialTheme {
        Surface(
            modifier = Modifier
                .safeContentPadding()
                .fillMaxSize(),
        ) {
            val currentSession = session
            if (currentSession == null) {
                LoginScreen(
                    users = schoolApp.auth.demoUsers(),
                    onLogin = { userId ->
                        schoolApp.auth.login(userId)?.let {
                            session = it
                            selectedModule = it.modules.firstOrNull() ?: ModuleKey.Schedule
                        }
                    },
                )
            } else {
                MainShell(
                    app = schoolApp,
                    session = currentSession,
                    selectedModule = selectedModule,
                    syncStatus = syncStatus,
                    refreshKey = refreshKey,
                    onModuleSelected = { selectedModule = it },
                    onLogout = { session = null },
                    onMutated = {
                        refreshKey += 1
                        syncStatus = schoolApp.sync.status()
                    },
                    onSync = {
                        syncStatus = schoolApp.sync.synchronize()
                        refreshKey += 1
                    },
                )
            }
        }
    }
}

@Composable
private fun LoginScreen(
    users: List<UserAccount>,
    onLogin: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Учебное приложение", style = MaterialTheme.typography.headlineMedium)
        Text("Выберите демо-пользователя для входа.")
        users.forEach { user ->
            Button(onClick = { onLogin(user.id) }) {
                Text("${user.fullName} · ${user.role.title}")
            }
        }
    }
}

@Composable
private fun MainShell(
    app: SchoolApp,
    session: Session,
    selectedModule: ModuleKey,
    syncStatus: SyncStatus,
    refreshKey: Int,
    onModuleSelected: (ModuleKey) -> Unit,
    onLogout: () -> Unit,
    onMutated: () -> Unit,
    onSync: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.34f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(session.user.fullName, style = MaterialTheme.typography.titleMedium)
            Text(session.user.role.title)
            HorizontalDivider()
            session.modules.forEach { module ->
                val selected = module == selectedModule
                if (selected) {
                    Button(onClick = { onModuleSelected(module) }, modifier = Modifier.fillMaxWidth()) {
                        Text(module.title)
                    }
                } else {
                    OutlinedButton(onClick = { onModuleSelected(module) }, modifier = Modifier.fillMaxWidth()) {
                        Text(module.title)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                Text("Выйти")
            }
            SyncPanel(syncStatus = syncStatus, onSync = onSync)
        }

        Column(
            modifier = Modifier
                .weight(0.66f)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(selectedModule.title, style = MaterialTheme.typography.headlineSmall)
            ModuleContent(
                app = app,
                session = session,
                module = selectedModule,
                refreshKey = refreshKey,
                onMutated = onMutated,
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
    onMutated: () -> Unit,
) {
    refreshKey.toString()
    when (module) {
        ModuleKey.Schedule -> ScheduleSection(app.schedule.lessonsFor(session.user))
        ModuleKey.Journal -> JournalSection(app, session, onMutated)
        ModuleKey.Grades -> GradesSection(app, session)
        ModuleKey.Attendance -> AttendanceSection(app, session)
        ModuleKey.Directory -> DirectorySection(app.admin.directorySummary())
        ModuleKey.Reports -> ReportsSection(app.analytics.classPerformance(), app.analytics.teacherLoads())
        ModuleKey.Admin -> AdminSection(app.admin.directorySummary())
    }
}

@Composable
private fun ScheduleSection(lessons: List<LessonDetails>) {
    if (lessons.isEmpty()) {
        Text("Для пользователя нет назначенных уроков.")
        return
    }
    lessons.forEach { details ->
        InfoCard(
            title = "${details.lesson.date}, урок ${details.slot.lessonNumber}: ${details.subject.title}",
            lines = listOf(
                "Класс: ${details.schoolClass.title}",
                "Учитель: ${details.replacement?.replacementTeacherId ?: details.teacher.fullName}",
                "Кабинет: ${details.replacement?.replacementRoomId ?: details.room.title}",
                "Тема: ${details.lesson.topic}",
                "Домашнее задание: ${details.lesson.homework}",
                replacementText(details.replacement),
            ).filter { it.isNotBlank() },
        )
    }
}

@Composable
private fun JournalSection(app: SchoolApp, session: Session, onMutated: () -> Unit) {
    val snapshot = app.database.snapshot()
    val classId = snapshot.classes.firstOrNull()?.id
    val lessons = classId?.let(app.journal::journalForClass).orEmpty()
    val student = snapshot.students.firstOrNull { it.classId == classId }
    Text("Журнал по классу ${snapshot.classes.firstOrNull { it.id == classId }?.title.orEmpty()}")
    lessons.forEach { details ->
        InfoCard(
            title = "${details.subject.title}: ${details.lesson.topic}",
            lines = listOf("Дата: ${details.lesson.date}", "Учитель: ${details.teacher.fullName}", "Кабинет: ${details.room.title}"),
        )
    }
    if (session.user.role == UserRole.Teacher || session.user.role == UserRole.Admin) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val targetLesson = lessons.firstOrNull()?.lesson
                    if (targetLesson != null && student != null) {
                        app.journal.setGrade(targetLesson.id, student.id, 5, "Работа на уроке")
                        onMutated()
                    }
                },
            ) {
                Text("Поставить оценку 5")
            }
            Button(
                onClick = {
                    val targetLesson = lessons.firstOrNull()?.lesson
                    if (targetLesson != null && student != null) {
                        app.journal.markAttendance(targetLesson.id, student.id, AttendanceStatus.Present)
                        onMutated()
                    }
                },
            ) {
                Text("Отметить присутствие")
            }
        }
    }
}

@Composable
private fun GradesSection(app: SchoolApp, session: Session) {
    val snapshot = app.database.snapshot()
    val studentId = session.user.linkedPersonId ?: snapshot.students.firstOrNull()?.id
    if (studentId == null) {
        Text("Нет данных ученика.")
        return
    }
    val journal = app.journal.journalForStudent(studentId)
    InfoCard(
        title = "${journal.student.fullName}, ${journal.schoolClass.title}",
        lines = journal.grades.map { grade ->
            "Оценка ${grade.value}: ${grade.comment.ifBlank { "без комментария" }}"
        }.ifEmpty { listOf("Оценок пока нет.") },
    )
}

@Composable
private fun AttendanceSection(app: SchoolApp, session: Session) {
    val snapshot = app.database.snapshot()
    val studentId = session.user.linkedPersonId ?: snapshot.students.firstOrNull()?.id
    if (studentId == null) {
        Text("Нет данных посещаемости.")
        return
    }
    val journal = app.journal.journalForStudent(studentId)
    InfoCard(
        title = "Посещаемость: ${journal.student.fullName}",
        lines = journal.attendance.map { record -> record.status.title }.ifEmpty { listOf("Отметок посещаемости пока нет.") },
    )
}

@Composable
private fun DirectorySection(summary: AdminDirectorySummary) {
    InfoCard(
        title = "Справочники",
        lines = listOf(
            "Пользователи: ${summary.users}",
            "Учащиеся: ${summary.students}",
            "Педагоги: ${summary.teachers}",
            "Классы: ${summary.classes}",
            "Предметы: ${summary.subjects}",
            "Кабинеты: ${summary.rooms}",
        ),
    )
}

@Composable
private fun ReportsSection(
    performance: List<ClassPerformanceReport>,
    loads: List<TeacherLoadReport>,
) {
    Text("Успеваемость по классам", style = MaterialTheme.typography.titleMedium)
    performance.forEach { report ->
        InfoCard(
            title = report.classTitle,
            lines = listOf(
                "Средний балл: ${formatAverage(report.averageGrade)}",
                "Оценок: ${report.gradeCount}",
                "Пропусков: ${report.absenceCount}",
            ),
        )
    }
    Text("Нагрузка учителей", style = MaterialTheme.typography.titleMedium)
    loads.forEach { report ->
        InfoCard(
            title = report.teacherName,
            lines = listOf("Часов в неделю: ${report.weeklyHours}", "Предметы: ${report.subjects.joinToString()}"),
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

private fun formatAverage(value: Double): String =
    (round(value * 10.0) / 10.0).toString()