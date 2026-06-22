package com.example.s_app

enum class UserRole(val title: String) {
    Admin("Администратор"),
    Teacher("Учитель"),
    Student("Ученик"),
    Parent("Родитель"),
}

enum class ModuleKey(val title: String) {
    Home("Главная"),
    Schedule("Расписание занятий"),
    Journal("Электронный журнал"),
    Grades("Успеваемость"),
    Attendance("Посещаемость"),
    Directory("Справочники"),
    Reports("Отчеты и аналитика"),
    Admin("Администрирование"),
    Profile("Профиль"),
}

enum class AttendanceStatus(val title: String) {
    Present("Присутствовал"),
    Absent("Отсутствовал"),
    Late("Опоздал"),
    Excused("Уважительная причина"),
}

enum class SyncState(val title: String) {
    Synced("Синхронизировано"),
    PendingUpload("Ожидает отправки"),
    Conflict("Требует проверки"),
}

enum class LessonType(val title: String) {
    Regular("Обычный урок"),
    Lab("Лабораторная"),
    Control("Контрольная"),
    Consultation("Консультация"),
}

data class RoleAccess(
    val role: UserRole,
    val modules: Set<ModuleKey>,
)

data class LinkedStudent(
    val studentId: Long,
    val fullName: String,
    val classId: Long,
    val classLabel: String,
)

data class UserAccount(
    val id: String,
    val fullName: String,
    val role: UserRole,
    val linkedPersonId: String? = null,
    val linkedStudents: List<LinkedStudent> = emptyList(),
    val login: String = "",
)

data class Student(
    val id: String,
    val fullName: String,
    val classId: String,
)

data class Teacher(
    val id: String,
    val fullName: String,
)

data class SchoolClass(
    val id: String,
    val title: String,
    val academicYearId: String,
)

data class AcademicYear(
    val id: String,
    val title: String,
    val startsAt: String,
    val endsAt: String,
)

data class Period(
    val id: String,
    val academicYearId: String,
    val title: String,
    val startsAt: String,
    val endsAt: String,
)

data class Enrollment(
    val id: String,
    val studentId: String,
    val classId: String,
    val enrolledAt: String,
)

data class Subject(
    val id: String,
    val title: String,
)

data class Curriculum(
    val id: String,
    val classId: String,
    val subjectId: String,
    val weeklyHours: Int,
)

data class StudySubgroup(
    val id: String,
    val classId: String,
    val title: String,
)

data class SubjectSubgroup(
    val id: String,
    val subjectId: String,
    val subgroupId: String,
)

data class BellSchedule(
    val id: String,
    val title: String,
)

data class LessonTime(
    val id: String,
    val bellScheduleId: String,
    val lessonNumber: Int,
    val startsAt: String,
    val endsAt: String,
)

data class Room(
    val id: String,
    val title: String,
)

data class TeacherLoad(
    val id: String,
    val teacherId: String,
    val classId: String,
    val subjectId: String,
    val periodId: String,
    val weeklyHours: Int,
)

data class ScheduleVersion(
    val id: String,
    val academicYearId: String,
    val title: String,
    val activeFrom: String,
    val isActive: Boolean,
)

data class ScheduleSlot(
    val id: String,
    val weekday: Int,
    val lessonNumber: Int,
)

data class ScheduleCell(
    val id: String,
    val versionId: String,
    val slotId: String,
    val classId: String,
    val subjectId: String,
    val teacherId: String,
    val roomId: String,
    val subgroupId: String? = null,
    val lessonType: LessonType = LessonType.Regular,
)

data class LessonOnDate(
    val id: String,
    val scheduleCellId: String,
    val date: String,
    val topic: String,
    val homework: String,
    val syncState: SyncState = SyncState.Synced,
)

data class ScheduleReplacement(
    val id: String,
    val lessonOnDateId: String,
    val replacementTeacherId: String? = null,
    val replacementRoomId: String? = null,
    val note: String,
    val syncState: SyncState = SyncState.PendingUpload,
)

data class GradeRecord(
    val id: String,
    val lessonOnDateId: String,
    val studentId: String,
    val value: Int,
    val comment: String,
    val syncState: SyncState = SyncState.PendingUpload,
)

data class AttendanceRecord(
    val id: String,
    val lessonOnDateId: String,
    val studentId: String,
    val status: AttendanceStatus,
    val syncState: SyncState = SyncState.PendingUpload,
)

data class SyncOperation(
    val id: String,
    val entityName: String,
    val entityId: String,
    val operation: String,
    val state: SyncState,
)

data class SchoolSnapshot(
    val users: List<UserAccount>,
    val roleAccess: List<RoleAccess>,
    val students: List<Student>,
    val teachers: List<Teacher>,
    val classes: List<SchoolClass>,
    val academicYears: List<AcademicYear>,
    val periods: List<Period>,
    val enrollments: List<Enrollment>,
    val subjects: List<Subject>,
    val curriculums: List<Curriculum>,
    val subgroups: List<StudySubgroup>,
    val subjectSubgroups: List<SubjectSubgroup>,
    val bellSchedules: List<BellSchedule>,
    val lessonTimes: List<LessonTime>,
    val rooms: List<Room>,
    val teacherLoads: List<TeacherLoad>,
    val scheduleVersions: List<ScheduleVersion>,
    val scheduleSlots: List<ScheduleSlot>,
    val scheduleCells: List<ScheduleCell>,
    val lessons: List<LessonOnDate>,
    val replacements: List<ScheduleReplacement>,
    val grades: List<GradeRecord>,
    val attendance: List<AttendanceRecord>,
    val syncQueue: List<SyncOperation>,
)
