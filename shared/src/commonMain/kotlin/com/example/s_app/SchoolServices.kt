package com.example.s_app

class SchoolApp(
    val database: SchoolDatabase,
    val auth: AuthService,
    val navigation: NavigationService,
    val schedule: ScheduleService,
    val journal: JournalService,
    val analytics: AnalyticsService,
    val admin: AdminService,
    val sync: SyncService,
) {
    companion object {
        fun createDemo(): SchoolApp {
            val database = InMemorySchoolDatabase.demo()
            return SchoolApp(
                database = database,
                auth = AuthService(database),
                navigation = NavigationService(database),
                schedule = ScheduleService(database),
                journal = JournalService(database),
                analytics = AnalyticsService(database),
                admin = AdminService(database),
                sync = SyncService(database, DemoFirestoreGateway()),
            )
        }
    }
}

data class Session(
    val user: UserAccount,
    val modules: List<ModuleKey>,
)

class AuthService(private val database: SchoolDatabase) {
    fun demoUsers(): List<UserAccount> = database.users()

    fun login(userId: String): Session? {
        val user = database.users().firstOrNull { it.id == userId } ?: return null
        return Session(user, database.accessibleModules(user.role))
    }
}

class NavigationService(private val database: SchoolDatabase) {
    fun modulesFor(user: UserAccount): List<ModuleKey> = database.accessibleModules(user.role)
}

class ScheduleService(private val database: SchoolDatabase) {
    fun lessonsFor(user: UserAccount): List<LessonDetails> =
        when (user.role) {
            UserRole.Teacher -> user.linkedPersonId?.let(database::teacherLessons).orEmpty()
            UserRole.Student, UserRole.Parent -> {
                val studentId = user.linkedPersonId ?: return emptyList()
                val student = database.snapshot().students.firstOrNull { it.id == studentId } ?: return emptyList()
                database.classLessons(student.classId)
            }
            UserRole.Admin -> database.snapshot().lessons.flatMap { lesson ->
                database.classLessonsForLesson(lesson.id)
            }
        }

    fun createReplacement(lessonId: String, replacementTeacherId: String?, replacementRoomId: String?, note: String) {
        database.addReplacement(lessonId, replacementTeacherId, replacementRoomId, note)
    }

    private fun SchoolDatabase.classLessonsForLesson(lessonId: String): List<LessonDetails> {
        val lesson = snapshot().lessons.firstOrNull { it.id == lessonId } ?: return emptyList()
        val cell = snapshot().scheduleCells.firstOrNull { it.id == lesson.scheduleCellId } ?: return emptyList()
        return classLessons(cell.classId).filter { it.lesson.id == lessonId }
    }
}

class JournalService(private val database: SchoolDatabase) {
    fun journalForClass(classId: String): List<LessonDetails> = database.classLessons(classId)

    fun journalForStudent(studentId: String): StudentJournal = database.studentJournal(studentId)

    fun setGrade(lessonId: String, studentId: String, value: Int, comment: String = "") {
        require(value in 1..5) { "Оценка должна быть от 1 до 5" }
        database.upsertGrade(lessonId, studentId, value, comment)
    }

    fun markAttendance(lessonId: String, studentId: String, status: AttendanceStatus) {
        database.markAttendance(lessonId, studentId, status)
    }
}

data class ClassPerformanceReport(
    val classTitle: String,
    val averageGrade: Double,
    val gradeCount: Int,
    val absenceCount: Int,
)

data class TeacherLoadReport(
    val teacherName: String,
    val weeklyHours: Int,
    val subjects: List<String>,
)

class AnalyticsService(private val database: SchoolDatabase) {
    fun classPerformance(): List<ClassPerformanceReport> {
        val snapshot = database.snapshot()
        return snapshot.classes.map { schoolClass ->
            val studentIds = snapshot.students.filter { it.classId == schoolClass.id }.map { it.id }.toSet()
            val classGrades = snapshot.grades.filter { it.studentId in studentIds }
            val average = if (classGrades.isEmpty()) 0.0 else classGrades.map { it.value }.average()
            val absences = snapshot.attendance.count {
                it.studentId in studentIds && it.status == AttendanceStatus.Absent
            }
            ClassPerformanceReport(
                classTitle = schoolClass.title,
                averageGrade = average,
                gradeCount = classGrades.size,
                absenceCount = absences,
            )
        }
    }

    fun teacherLoads(): List<TeacherLoadReport> {
        val snapshot = database.snapshot()
        return snapshot.teachers.map { teacher ->
            val loads = snapshot.teacherLoads.filter { it.teacherId == teacher.id }
            TeacherLoadReport(
                teacherName = teacher.fullName,
                weeklyHours = loads.sumOf { it.weeklyHours },
                subjects = loads.mapNotNull { load -> snapshot.subjects.firstOrNull { it.id == load.subjectId }?.title }.distinct(),
            )
        }
    }
}

data class AdminDirectorySummary(
    val users: Int,
    val students: Int,
    val teachers: Int,
    val classes: Int,
    val subjects: Int,
    val rooms: Int,
    val scheduleVersions: Int,
)

class AdminService(private val database: SchoolDatabase) {
    fun directorySummary(): AdminDirectorySummary {
        val snapshot = database.snapshot()
        return AdminDirectorySummary(
            users = snapshot.users.size,
            students = snapshot.students.size,
            teachers = snapshot.teachers.size,
            classes = snapshot.classes.size,
            subjects = snapshot.subjects.size,
            rooms = snapshot.rooms.size,
            scheduleVersions = snapshot.scheduleVersions.size,
        )
    }
}

interface FirestoreGateway {
    fun push(operations: List<SyncOperation>)
    fun pull(): SchoolSnapshot?
}

class DemoFirestoreGateway : FirestoreGateway {
    private var lastUploadCount: Int = 0

    override fun push(operations: List<SyncOperation>) {
        lastUploadCount += operations.size
    }

    override fun pull(): SchoolSnapshot? = null

    fun uploadedOperations(): Int = lastUploadCount
}

data class SyncStatus(
    val isOnline: Boolean,
    val pendingOperations: Int,
    val lastMessage: String,
)

class SyncService(
    private val database: SchoolDatabase,
    private val gateway: FirestoreGateway,
) {
    private var online = true

    fun status(): SyncStatus = SyncStatus(
        isOnline = online,
        pendingOperations = database.pendingSyncOperations().size,
        lastMessage = if (online) "Готово к обмену с Firebase Firestore" else "Офлайн: изменения будут отправлены позже",
    )

    fun setOnline(value: Boolean) {
        online = value
    }

    fun synchronize(): SyncStatus {
        if (!online) return status()
        val pending = database.pendingSyncOperations()
        gateway.push(pending)
        gateway.pull()
        database.markAllSynced()
        return SyncStatus(
            isOnline = true,
            pendingOperations = database.pendingSyncOperations().size,
            lastMessage = "Синхронизировано операций: ${pending.size}",
        )
    }
}
