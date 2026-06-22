package com.example.s_app

import com.example.s_app.database.createAuthDatabase

class SchoolApp(
    val sqlDatabase: com.example.s_app.database.SchoolDatabase,
    val loginService: LoginService,
    val journalSql: JournalSqlService,
    val scheduleSql: ScheduleSqlService,
    val attendanceSql: AttendanceSqlService,
    val adminSql: AdminSqlService,
    val analyticsSql: AnalyticsSqlService,
    val homeSql: HomeSqlService,
    val profileSql: ProfileSqlService,
    val sync: SyncSqlService,
    val auth: AuthService,
) {

    
    companion object {
        fun createDemo(): SchoolApp {
            val sqlDatabase = createAuthDatabase()
            val loginService = LoginService(sqlDatabase)
            val adminSql = AdminSqlService(sqlDatabase)
            adminSql.resolveDefaultBellScheduleId()?.let { adminSql.syncActiveTimetableWithBellSchedule(it) }
            return SchoolApp(
                sqlDatabase = sqlDatabase,
                loginService = loginService,
                journalSql = JournalSqlService(sqlDatabase),
                scheduleSql = ScheduleSqlService(sqlDatabase),
                attendanceSql = AttendanceSqlService(sqlDatabase),
                adminSql = adminSql,
                analyticsSql = AnalyticsSqlService(sqlDatabase),
                homeSql = HomeSqlService(sqlDatabase),
                profileSql = ProfileSqlService(sqlDatabase),
                sync = SyncSqlService(sqlDatabase),
                auth = AuthService(loginService),
            )
        }
    }
}

data class Session(
    val user: UserAccount,
    val modules: List<ModuleKey>,
)

fun Session.linkedStudentIds(): List<Long> = when {
    user.linkedStudents.isNotEmpty() -> user.linkedStudents.map { it.studentId }
    user.linkedPersonId?.startsWith("student-") == true ->
        listOfNotNull(user.linkedPersonId.removePrefix("student-").toLongOrNull())
    else -> emptyList()
}

fun Session.isFamilyView(): Boolean =
    user.role == UserRole.Student || user.role == UserRole.Parent

class AuthService(
    private val loginService: LoginService,
) {
    fun authenticate(login: String, password: String): Session? =
        loginService.authenticate(login, password)
}

class LoginService(
    private val authDatabase: com.example.s_app.database.SchoolDatabase,
) {
    fun authenticate(login: String, password: String): Session? {
        val queries = authDatabase.schoolDatabaseQueries
        val profile = queries.selectLoginUser(login).executeAsOneOrNull() ?: return null
        if (!profile.is_active) return null
        if (!PasswordHasher.verifyPassword(password, profile.password_hash)) return null

        val role = profile.role_id.toUserRole() ?: return null
        val fullName = listOf(profile.user_surname, profile.user_name, profile.patronymic_user)
            .filterNotNull()
            .joinToString(" ")
        val linkedStudents = when (role) {
            UserRole.Student -> {
                val studentId = queries.selectStudentIdByUserId(profile.user_id).executeAsOneOrNull()
                studentId?.let { listOf(linkStudentRow(queries, it)) }.orEmpty()
            }
            UserRole.Parent -> profile.phone_user?.let { parentPhone ->
                queries.selectAllStudentsForParentLink().executeAsList()
                    .filter { phonesMatch(parentPhone, it.parent_phone) }
                    .map { row ->
                        LinkedStudent(
                            studentId = row.student_id,
                            fullName = formatPersonName(row.user_surname, row.user_name, row.patronymic_user),
                            classId = row.class_id ?: 0L,
                            classLabel = if (row.class_id != null) "${row.parallel}${row.class_letter}" else "—",
                        )
                    }
            }.orEmpty()
            else -> emptyList()
        }
        val linkedPersonId = when (role) {
            UserRole.Teacher -> queries.selectTeacherIdByUserId(profile.user_id).executeAsOneOrNull()?.let { "teacher-$it" }
            UserRole.Student -> linkedStudents.firstOrNull()?.let { "student-${it.studentId}" }
            UserRole.Parent -> linkedStudents.firstOrNull()?.let { "student-${it.studentId}" }
            else -> null
        }
        val user = UserAccount(
            id = "user-${profile.login}",
            fullName = fullName,
            role = role,
            linkedPersonId = linkedPersonId,
            linkedStudents = linkedStudents,
            login = profile.login,
        )
        return Session(user, RoleModuleAccess.modulesFor(role))
    }
}

object RoleModuleAccess {
    fun modulesFor(role: UserRole): List<ModuleKey> = when (role) {
        UserRole.Admin -> listOf(
            ModuleKey.Home,
            ModuleKey.Schedule,
            ModuleKey.Journal,
            ModuleKey.Attendance,
            ModuleKey.Directory,
            ModuleKey.Reports,
            ModuleKey.Admin,
        )
        UserRole.Teacher -> listOf(
            ModuleKey.Home,
            ModuleKey.Schedule,
            ModuleKey.Journal,
            ModuleKey.Attendance,
            ModuleKey.Reports,
        )
        UserRole.Student, UserRole.Parent -> listOf(
            ModuleKey.Home,
            ModuleKey.Schedule,
            ModuleKey.Journal,
            ModuleKey.Attendance,
        )
    }
}

private fun linkStudentRow(
    queries: com.example.s_app.database.SchoolDatabaseQueries,
    studentId: Long,
): LinkedStudent {
    val row = queries.selectStudentBrief(studentId).executeAsOneOrNull()
    return LinkedStudent(
        studentId = studentId,
        fullName = row?.let { formatPersonName(it.user_surname, it.user_name, it.patronymic_user) } ?: "Ученик $studentId",
        classId = queries.selectStudentClassId(studentId).executeAsOneOrNull() ?: 0L,
        classLabel = row?.let { "${it.parallel}${it.class_letter}" } ?: "—",
    )
}

private fun formatPersonName(surname: String, name: String, patronymic: String?): String =
    listOfNotNull(surname, name, patronymic?.takeIf { it.isNotBlank() }).joinToString(" ")

private fun Long.toUserRole(): UserRole? = when (this) {
    1L -> UserRole.Admin
    2L -> UserRole.Teacher
    3L -> UserRole.Student
    4L -> UserRole.Parent
    else -> null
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

data class StudentPerformanceReport(
    val studentId: Long,
    val studentName: String,
    val classTitle: String,
    val averageGrade: Double,
    val gradeCount: Int,
    val absenceCount: Int,
    val qualityGradeCount: Int,
)

data class AdminDirectorySummary(
    val users: Int,
    val students: Int,
    val teachers: Int,
    val classes: Int,
    val subjects: Int,
    val rooms: Int,
    val scheduleVersions: Int,
)

data class DirectoryClassRow(
    val id: Long,
    val classLabel: String,
    val parallel: Int,
    val classLetter: String,
    val parallelLabel: String,
    val studentsCount: Int,
    val studentsLabel: String,
    val classTeacherId: Long?,
    val classTeacher: String,
    val roomLabel: String,
)

data class DirectoryStudentRow(
    val id: Long,
    val userId: Long,
    val surname: String,
    val name: String,
    val patronymic: String?,
    val fullName: String,
    val login: String,
    val classId: Long?,
    val classLabel: String,
    val email: String,
    val phone: String,
    val birthDate: String,
    val gender: String,
    val address: String,
    val parentPhone: String,
    val hasSocialBenefits: Boolean,
)

data class DirectoryTeacherRow(
    val id: Long,
    val userId: Long,
    val surname: String,
    val name: String,
    val patronymic: String?,
    val fullName: String,
    val email: String,
    val phone: String,
    val login: String,
)

data class DirectorySubjectRow(
    val id: Long,
    val name: String,
    val shortName: String,
)

data class DirectoryPeriodRow(
    val id: Long,
    val periodNumber: Int,
    val periodName: String,
    val periodType: String,
    val startDate: String,
    val endDate: String,
)

data class DirectoryScheduleVersionRow(
    val id: Long,
    val periodId: Long,
    val periodLabel: String,
    val versionName: String,
    val effectiveFrom: String,
    val effectiveTo: String?,
    val isActive: Boolean,
)

data class DirectoryReplacementRow(
    val id: Long,
    val replacementDate: String,
    val groupName: String,
    val lessonNumber: Int,
    val originalSubject: String,
    val originalTeacherSurname: String,
    val replacementSubject: String?,
    val replacementTeacherSurname: String?,
    val replacementRoom: String?,
    val replacementKind: String,
    val timetableCellId: Long,
    val replacementTeacherId: Long?,
    val replacementSubjectId: Long?,
    val roomId: Long?,
)

data class DirectoryTeacherOption(
    val id: Long,
    val label: String,
)

data class DirectoryClassOption(
    val id: Long,
    val label: String,
)

data class DirectoryPeriodOption(
    val id: Long,
    val label: String,
)

data class DirectoryTimetableCellOption(
    val id: Long,
    val label: String,
)

data class DirectorySubjectOption(
    val id: Long,
    val label: String,
)

data class DirectoryRoomOption(
    val id: Long,
    val label: String,
)

data class DirectoryStudyGroupOption(
    val id: Long,
    val label: String,
    val groupName: String,
)

data class DirectoryRoleOption(
    val id: Long,
    val label: String,
)

data class DirectoryRoomRow(
    val id: Long,
    val roomNumber: String,
    val building: String,
    val capacity: Int,
)

data class DirectoryAcademicYearRow(
    val id: Long,
    val yearName: String,
    val startDate: String,
    val endDate: String,
    val isCurrent: Boolean,
)

data class DirectoryUserRow(
    val id: Long,
    val fullName: String,
    val login: String,
    val email: String,
    val phone: String,
    val roleId: Long,
    val roleName: String,
    val isActive: Boolean,
)

data class DirectoryRoleRow(
    val id: Long,
    val roleName: String,
)

data class DirectoryClassSubjectRow(
    val id: Long,
    val classId: Long,
    val classLabel: String,
    val subjectId: Long,
    val subjectName: String,
    val hoursPerWeek: Int,
)

data class DirectoryTeacherAssignmentRow(
    val id: Long,
    val teacherId: Long,
    val teacherName: String,
    val groupName: String,
    val classLabel: String,
    val subjectName: String,
    val studyGroupId: Long,
    val subjectId: Long,
)

data class DirectoryBellScheduleRow(
    val id: Long,
    val scheduleName: String,
    val parallelFrom: Int,
    val parallelTo: Int,
    val isDefault: Boolean,
)

data class RoomDirectoryInput(
    val roomNumber: String,
    val building: String,
    val capacity: Int,
)

data class AcademicYearDirectoryInput(
    val yearName: String,
    val startDate: String,
    val endDate: String,
    val isCurrent: Boolean,
)

data class ClassSubjectDirectoryInput(
    val classId: Long,
    val subjectId: Long,
    val hoursPerWeek: Int,
)

data class TeacherAssignmentDirectoryInput(
    val teacherId: Long,
    val studyGroupId: Long,
    val subjectId: Long,
)

data class BellScheduleDirectoryInput(
    val scheduleName: String,
    val parallelFrom: Int,
    val parallelTo: Int,
    val isDefault: Boolean,
)

data class DirectoryBellPeriodRow(
    val id: Long,
    val scheduleId: Long,
    val lessonNumber: Int,
    val startTime: String,
    val endTime: String,
)

data class BellPeriodDirectoryInput(
    val scheduleId: Long,
    val lessonNumber: Int,
    val startTime: String,
    val endTime: String,
)

data class TimetableEditorRow(
    val cellId: Long,
    val weekday: Int,
    val lessonNumber: Int,
    val timeLabel: String,
    val studyGroupId: Long,
    val groupName: String,
    val subjectId: Long,
    val subjectName: String,
    val teacherId: Long,
    val teacherName: String,
    val roomId: Long,
    val roomLabel: String,
    val weekParity: WeekParityMode,
    val cellNote: String?,
)

data class TimetableCellInput(
    val versionId: Long,
    val weekday: Int,
    val lessonNumber: Int,
    val studyGroupId: Long,
    val subjectId: Long,
    val teacherId: Long,
    val roomId: Long,
    val weekParity: WeekParityMode,
    val cellNote: String?,
)

data class ClassDirectoryInput(
    val parallel: Int,
    val classLetter: String,
    val classTeacherId: Long?,
)

data class StudentDirectoryInput(
    val surname: String,
    val name: String,
    val patronymic: String?,
    val email: String,
    val phone: String,
    val birthDate: String,
    val gender: String,
    val address: String,
    val parentPhone: String,
    val hasSocialBenefits: Boolean,
    val classId: Long?,
    val login: String = "",
    val password: String = "",
)

data class TeacherDirectoryInput(
    val surname: String,
    val name: String,
    val patronymic: String?,
    val email: String,
    val phone: String,
    val login: String,
    val password: String = "",
)

data class SubjectDirectoryInput(
    val name: String,
    val shortName: String,
)

data class PeriodDirectoryInput(
    val periodNumber: Int,
    val periodName: String,
    val periodType: String,
    val startDate: String,
    val endDate: String,
)

data class ScheduleVersionDirectoryInput(
    val periodId: Long,
    val versionName: String,
    val effectiveFrom: String,
    val effectiveTo: String?,
    val isActive: Boolean,
)

data class ReplacementDirectoryInput(
    val replacementDate: String,
    val timetableCellId: Long,
    val replacementTeacherId: Long?,
    val replacementSubjectId: Long?,
    val roomId: Long?,
    val replacementKind: String,
)

sealed class DirectoryCrudResult {
    data object Success : DirectoryCrudResult()
    data class Error(val message: String) : DirectoryCrudResult()
}

interface FirestoreGateway {
    @Deprecated("Используйте com.example.s_app.sync.FirestoreGateway")
    fun push(operations: List<SyncOperation>)
    @Deprecated("Используйте com.example.s_app.sync.FirestoreGateway")
    fun pull(): SchoolSnapshot?
}

@Deprecated("Используйте com.example.s_app.sync.DemoFirestoreGateway")
class DemoFirestoreGateway : FirestoreGateway {
    override fun push(operations: List<SyncOperation>) = Unit
    override fun pull(): SchoolSnapshot? = null
}
