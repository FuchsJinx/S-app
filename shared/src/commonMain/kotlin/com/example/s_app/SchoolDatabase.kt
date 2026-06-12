package com.example.s_app

interface SchoolDatabase {
    fun snapshot(): SchoolSnapshot
    fun users(): List<UserAccount>
    fun accessibleModules(role: UserRole): List<ModuleKey>
    fun teacherLessons(teacherId: String): List<LessonDetails>
    fun classLessons(classId: String): List<LessonDetails>
    fun studentJournal(studentId: String): StudentJournal
    fun upsertGrade(lessonId: String, studentId: String, value: Int, comment: String)
    fun markAttendance(lessonId: String, studentId: String, status: AttendanceStatus)
    fun addReplacement(lessonId: String, replacementTeacherId: String?, replacementRoomId: String?, note: String)
    fun pendingSyncOperations(): List<SyncOperation>
    fun markAllSynced()
}

data class LessonDetails(
    val lesson: LessonOnDate,
    val cell: ScheduleCell,
    val slot: ScheduleSlot,
    val subject: Subject,
    val teacher: Teacher,
    val room: Room,
    val schoolClass: SchoolClass,
    val replacement: ScheduleReplacement? = null,
)

data class StudentJournal(
    val student: Student,
    val schoolClass: SchoolClass,
    val grades: List<GradeRecord>,
    val attendance: List<AttendanceRecord>,
)

class InMemorySchoolDatabase private constructor(
    private val roleAccess: MutableList<RoleAccess>,
    private val users: MutableList<UserAccount>,
    private val students: MutableList<Student>,
    private val teachers: MutableList<Teacher>,
    private val classes: MutableList<SchoolClass>,
    private val academicYears: MutableList<AcademicYear>,
    private val periods: MutableList<Period>,
    private val enrollments: MutableList<Enrollment>,
    private val subjects: MutableList<Subject>,
    private val curriculums: MutableList<Curriculum>,
    private val subgroups: MutableList<StudySubgroup>,
    private val subjectSubgroups: MutableList<SubjectSubgroup>,
    private val bellSchedules: MutableList<BellSchedule>,
    private val lessonTimes: MutableList<LessonTime>,
    private val rooms: MutableList<Room>,
    private val teacherLoads: MutableList<TeacherLoad>,
    private val scheduleVersions: MutableList<ScheduleVersion>,
    private val scheduleSlots: MutableList<ScheduleSlot>,
    private val scheduleCells: MutableList<ScheduleCell>,
    private val lessons: MutableList<LessonOnDate>,
    private val replacements: MutableList<ScheduleReplacement>,
    private val grades: MutableList<GradeRecord>,
    private val attendance: MutableList<AttendanceRecord>,
    private val syncQueue: MutableList<SyncOperation>,
) : SchoolDatabase {
    override fun snapshot(): SchoolSnapshot = SchoolSnapshot(
        users = users.toList(),
        roleAccess = roleAccess.toList(),
        students = students.toList(),
        teachers = teachers.toList(),
        classes = classes.toList(),
        academicYears = academicYears.toList(),
        periods = periods.toList(),
        enrollments = enrollments.toList(),
        subjects = subjects.toList(),
        curriculums = curriculums.toList(),
        subgroups = subgroups.toList(),
        subjectSubgroups = subjectSubgroups.toList(),
        bellSchedules = bellSchedules.toList(),
        lessonTimes = lessonTimes.toList(),
        rooms = rooms.toList(),
        teacherLoads = teacherLoads.toList(),
        scheduleVersions = scheduleVersions.toList(),
        scheduleSlots = scheduleSlots.toList(),
        scheduleCells = scheduleCells.toList(),
        lessons = lessons.toList(),
        replacements = replacements.toList(),
        grades = grades.toList(),
        attendance = attendance.toList(),
        syncQueue = syncQueue.toList(),
    )

    override fun users(): List<UserAccount> = users.toList()

    override fun accessibleModules(role: UserRole): List<ModuleKey> =
        roleAccess.firstOrNull { it.role == role }
            ?.modules
            ?.toList()
            ?: emptyList()

    override fun teacherLessons(teacherId: String): List<LessonDetails> =
        lessonDetails().filter { it.cell.teacherId == teacherId || it.replacement?.replacementTeacherId == teacherId }

    override fun classLessons(classId: String): List<LessonDetails> =
        lessonDetails().filter { it.cell.classId == classId }

    override fun studentJournal(studentId: String): StudentJournal {
        val student = students.first { it.id == studentId }
        val schoolClass = classes.first { it.id == student.classId }
        return StudentJournal(
            student = student,
            schoolClass = schoolClass,
            grades = grades.filter { it.studentId == studentId },
            attendance = attendance.filter { it.studentId == studentId },
        )
    }

    override fun upsertGrade(lessonId: String, studentId: String, value: Int, comment: String) {
        grades.removeAll { it.lessonOnDateId == lessonId && it.studentId == studentId }
        val id = "grade-${lessonId}-$studentId"
        grades += GradeRecord(
            id = id,
            lessonOnDateId = lessonId,
            studentId = studentId,
            value = value,
            comment = comment,
        )
        queueSync("grade_records", id, "upsert")
    }

    override fun markAttendance(lessonId: String, studentId: String, status: AttendanceStatus) {
        attendance.removeAll { it.lessonOnDateId == lessonId && it.studentId == studentId }
        val id = "attendance-${lessonId}-$studentId"
        attendance += AttendanceRecord(
            id = id,
            lessonOnDateId = lessonId,
            studentId = studentId,
            status = status,
        )
        queueSync("attendance_records", id, "upsert")
    }

    override fun addReplacement(lessonId: String, replacementTeacherId: String?, replacementRoomId: String?, note: String) {
        replacements.removeAll { it.lessonOnDateId == lessonId }
        val id = "replacement-$lessonId"
        replacements += ScheduleReplacement(
            id = id,
            lessonOnDateId = lessonId,
            replacementTeacherId = replacementTeacherId,
            replacementRoomId = replacementRoomId,
            note = note,
        )
        queueSync("schedule_replacements", id, "upsert")
    }

    override fun pendingSyncOperations(): List<SyncOperation> =
        syncQueue.filter { it.state == SyncState.PendingUpload }

    override fun markAllSynced() {
        syncQueue.clear()
    }

    private fun lessonDetails(): List<LessonDetails> =
        lessons.mapNotNull { lesson ->
            val cell = scheduleCells.firstOrNull { it.id == lesson.scheduleCellId } ?: return@mapNotNull null
            val slot = scheduleSlots.firstOrNull { it.id == cell.slotId } ?: return@mapNotNull null
            val subject = subjects.firstOrNull { it.id == cell.subjectId } ?: return@mapNotNull null
            val teacher = teachers.firstOrNull { it.id == cell.teacherId } ?: return@mapNotNull null
            val room = rooms.firstOrNull { it.id == cell.roomId } ?: return@mapNotNull null
            val schoolClass = classes.firstOrNull { it.id == cell.classId } ?: return@mapNotNull null
            LessonDetails(
                lesson = lesson,
                cell = cell,
                slot = slot,
                subject = subject,
                teacher = teacher,
                room = room,
                schoolClass = schoolClass,
                replacement = replacements.firstOrNull { it.lessonOnDateId == lesson.id },
            )
        }

    private fun queueSync(entityName: String, entityId: String, operation: String) {
        syncQueue += SyncOperation(
            id = "sync-${syncQueue.size + 1}",
            entityName = entityName,
            entityId = entityId,
            operation = operation,
            state = SyncState.PendingUpload,
        )
    }

    companion object {
        fun demo(): InMemorySchoolDatabase {
            val academicYear = AcademicYear("year-2026", "2026/2027", "2026-09-01", "2027-05-31")
            val period = Period("period-1", academicYear.id, "1 четверть", "2026-09-01", "2026-10-31")
            val class9a = SchoolClass("class-9a", "9А", academicYear.id)
            val class10b = SchoolClass("class-10b", "10Б", academicYear.id)
            val math = Subject("subject-math", "Алгебра")
            val physics = Subject("subject-physics", "Физика")
            val literature = Subject("subject-literature", "Литература")
            val teacherMath = Teacher("teacher-ivanova", "Иванова Мария Петровна")
            val teacherPhysics = Teacher("teacher-petrov", "Петров Алексей Сергеевич")
            val students = mutableListOf(
                Student("student-smirnov", "Смирнов Илья", class9a.id),
                Student("student-kuznetsova", "Кузнецова Анна", class9a.id),
                Student("student-orlova", "Орлова София", class10b.id),
            )
            val rooms = mutableListOf(Room("room-201", "201"), Room("room-305", "305"), Room("room-110", "110"))
            val slots = mutableListOf(
                ScheduleSlot("slot-mon-1", weekday = 1, lessonNumber = 1),
                ScheduleSlot("slot-mon-2", weekday = 1, lessonNumber = 2),
                ScheduleSlot("slot-tue-1", weekday = 2, lessonNumber = 1),
            )
            val version = ScheduleVersion("schedule-v1", academicYear.id, "Основное расписание", "2026-09-01", true)
            val cells = mutableListOf(
                ScheduleCell("cell-1", version.id, slots[0].id, class9a.id, math.id, teacherMath.id, rooms[0].id),
                ScheduleCell("cell-2", version.id, slots[1].id, class9a.id, physics.id, teacherPhysics.id, rooms[1].id, lessonType = LessonType.Lab),
                ScheduleCell("cell-3", version.id, slots[2].id, class10b.id, literature.id, teacherMath.id, rooms[2].id),
            )
            val lessons = mutableListOf(
                LessonOnDate("lesson-1", cells[0].id, "2026-09-07", "Линейные уравнения", "Параграф 3, задачи 1-5"),
                LessonOnDate("lesson-2", cells[1].id, "2026-09-07", "Измерение скорости", "Оформить лабораторную"),
                LessonOnDate("lesson-3", cells[2].id, "2026-09-08", "Серебряный век", "Подготовить сообщение"),
            )
            val attendance = mutableListOf(
                AttendanceRecord("attendance-lesson-1-student-smirnov", lessons[0].id, students[0].id, AttendanceStatus.Present, SyncState.Synced),
                AttendanceRecord("attendance-lesson-1-student-kuznetsova", lessons[0].id, students[1].id, AttendanceStatus.Late, SyncState.Synced),
            )
            val grades = mutableListOf(
                GradeRecord("grade-lesson-1-student-smirnov", lessons[0].id, students[0].id, 5, "Активная работа", SyncState.Synced),
                GradeRecord("grade-lesson-1-student-kuznetsova", lessons[0].id, students[1].id, 4, "Домашняя работа", SyncState.Synced),
            )
            return InMemorySchoolDatabase(
                roleAccess = mutableListOf(
                    RoleAccess(UserRole.Admin, ModuleKey.entries.toSet()),
                    RoleAccess(UserRole.Teacher, setOf(ModuleKey.Schedule, ModuleKey.Journal, ModuleKey.Grades, ModuleKey.Attendance, ModuleKey.Reports)),
                    RoleAccess(UserRole.Student, setOf(ModuleKey.Schedule, ModuleKey.Grades, ModuleKey.Attendance)),
                    RoleAccess(UserRole.Parent, setOf(ModuleKey.Schedule, ModuleKey.Grades, ModuleKey.Attendance)),
                ),
                users = mutableListOf(
                    UserAccount("user-admin", "Администратор школы", UserRole.Admin),
                    UserAccount("user-teacher", teacherMath.fullName, UserRole.Teacher, teacherMath.id),
                    UserAccount("user-student", students[0].fullName, UserRole.Student, students[0].id),
                ),
                students = students,
                teachers = mutableListOf(teacherMath, teacherPhysics),
                classes = mutableListOf(class9a, class10b),
                academicYears = mutableListOf(academicYear),
                periods = mutableListOf(period),
                enrollments = mutableListOf(
                    Enrollment("enrollment-1", students[0].id, class9a.id, "2026-09-01"),
                    Enrollment("enrollment-2", students[1].id, class9a.id, "2026-09-01"),
                    Enrollment("enrollment-3", students[2].id, class10b.id, "2026-09-01"),
                ),
                subjects = mutableListOf(math, physics, literature),
                curriculums = mutableListOf(
                    Curriculum("curriculum-1", class9a.id, math.id, 4),
                    Curriculum("curriculum-2", class9a.id, physics.id, 2),
                    Curriculum("curriculum-3", class10b.id, literature.id, 3),
                ),
                subgroups = mutableListOf(StudySubgroup("subgroup-9a-1", class9a.id, "9А / 1 подгруппа")),
                subjectSubgroups = mutableListOf(SubjectSubgroup("subject-subgroup-1", physics.id, "subgroup-9a-1")),
                bellSchedules = mutableListOf(BellSchedule("bell-main", "Основной режим звонков")),
                lessonTimes = mutableListOf(
                    LessonTime("lesson-time-1", "bell-main", 1, "08:30", "09:15"),
                    LessonTime("lesson-time-2", "bell-main", 2, "09:25", "10:10"),
                ),
                rooms = rooms,
                teacherLoads = mutableListOf(
                    TeacherLoad("load-1", teacherMath.id, class9a.id, math.id, period.id, 4),
                    TeacherLoad("load-2", teacherPhysics.id, class9a.id, physics.id, period.id, 2),
                ),
                scheduleVersions = mutableListOf(version),
                scheduleSlots = slots,
                scheduleCells = cells,
                lessons = lessons,
                replacements = mutableListOf(),
                grades = grades,
                attendance = attendance,
                syncQueue = mutableListOf(),
            )
        }
    }
}
