package com.example.s_app.database

import com.example.s_app.PasswordHasher
import kotlin.random.Random

/**
 * Полное заполнение БД реалистичными демо-данными.
 * Целевой объём: до 100 записей в справочниках, где это применимо.
 */
object SchoolDatabaseBulkSeed {

    const val STUDENT_COUNT = 100
    const val TEACHER_COUNT = 25
    const val ROOM_COUNT = 100
    const val TIMETABLE_CELL_COUNT = 100
    const val SCHEDULE_REPLACEMENT_COUNT = 100
    const val SUBGROUP_MEMBERSHIP_COUNT = 100
    const val CLASS_COUNT = 10

    private val rnd = Random(2026)

    private val maleNames = listOf(
        "Александр", "Дмитрий", "Максим", "Иван", "Артём", "Михаил", "Даниил", "Кирилл",
        "Андрей", "Егор", "Илья", "Алексей", "Роман", "Сергей", "Владимир", "Никита",
        "Павел", "Глеб", "Константин", "Тимофей", "Матвей", "Фёдор", "Георгий", "Ярослав", "Виктор",
    )
    private val femaleNames = listOf(
        "Анна", "Мария", "Елена", "Дарья", "Алина", "Полина", "Екатерина", "София",
        "Виктория", "Валерия", "Ксения", "Арина", "Вероника", "Милана", "Ульяна", "Татьяна",
        "Ольга", "Наталья", "Юлия", "Ирина", "Светлана", "Людмила", "Надежда", "Василиса", "Кира",
    )
    private val patronymicsMale = listOf(
        "Александрович", "Сергеевич", "Дмитриевич", "Андреевич", "Игоревич", "Петрович",
        "Алексеевич", "Владимирович", "Николаевич", "Романович", "Михайлович", "Евгеньевич",
    )
    private val patronymicsFemale = listOf(
        "Александровна", "Сергеевна", "Дмитриевна", "Андреевна", "Игоревна", "Петровна",
        "Алексеевна", "Владимировна", "Николаевна", "Романовна", "Михайловна", "Евгеньевна",
    )
    private val surnames = listOf(
        "Иванов", "Петров", "Сидоров", "Смирнов", "Кузнецов", "Попов", "Васильев", "Соколов",
        "Михайлов", "Новиков", "Фёдоров", "Морозов", "Волков", "Алексеев", "Лебедев", "Семёнов",
        "Егоров", "Павлов", "Козлов", "Степанов", "Николаев", "Орлов", "Андреев", "Макаров", "Никитин",
        "Захаров", "Зайцев", "Соловьёв", "Борисов", "Яковлев", "Григорьев", "Романов", "Воробьёв",
        "Сергеев", "Кузьмин", "Фролов", "Александров", "Дмитриев", "Королёв", "Гусев", "Киселёв",
        "Ильин", "Максимов", "Поляков", "Сорокин", "Виноградов", "Ковалёв", "Белов", "Медведев",
        "Антонов", "Тарасов", "Жуков", "Баранов", "Филиппов", "Комаров", "Давыдов", "Беляев",
        "Герасимов", "Богданов", "Осипов", "Сидорова", "Кузнецова", "Попова", "Васильева", "Соколова",
        "Михайлова", "Новикова", "Фёдорова", "Морозова", "Волкова", "Алексеева", "Лебедева", "Семёнова",
        "Егорова", "Павлова", "Козлова", "Степанова", "Николаева", "Орлова", "Андреева", "Макарова",
        "Никитина", "Захарова", "Зайцева", "Соловьёва", "Борисова", "Яковлева", "Григорьева", "Романова",
        "Воробьёва", "Сергеева", "Кузьмина", "Фролова", "Александрова", "Дмитриева", "Королёва", "Гусева",
        "Киселёва", "Ильина", "Максимова", "Полякова", "Сорокина", "Виноградова",
    )
    private val streets = listOf(
        "ул. Школьная", "ул. Центральная", "ул. Садовая", "ул. Лесная", "ул. Мира",
        "ул. Победы", "пр. Науки", "ул. Гагарина", "ул. Советская", "ул. Зелёная",
        "ул. Пушкина", "ул. Ленина", "ул. Кирова", "ул. Чехова", "ул. Тургенева",
    )
    private val buildings = listOf(
        "Главный корпус", "Лабораторный корпус", "Корпус А", "Корпус Б", "Спортивный корпус",
    )
    private val subjects = listOf(
        "Алгебра" to "Алг.",
        "Геометрия" to "Геом.",
        "Русский язык" to "Рус.",
        "Литература" to "Лит.",
        "Физика" to "Физ.",
        "Химия" to "Хим.",
        "Биология" to "Биол.",
        "История" to "Ист.",
        "Обществознание" to "Общ.",
        "География" to "Геог.",
        "Информатика" to "Инф.",
        "Английский язык" to "Англ.",
        "Немецкий язык" to "Нем.",
        "Физическая культура" to "Физ-ра",
        "ОБЖ" to "ОБЖ",
        "ИЗО" to "ИЗО",
        "Музыка" to "Муз.",
        "Технология" to "Техн.",
        "Астрономия" to "Аст.",
        "Экология" to "Экол.",
        "Право" to "Право",
        "Экономика" to "Экон.",
        "Черчение" to "Черт.",
        "Основы безопасности" to "Осн.без.",
        "Риторика" to "Рит.",
        "Философия" to "Фил.",
        "Основы финансовой грамотности" to "Фин.гр.",
        "Проектная деятельность" to "Проект",
        "Родной язык" to "Родн.",
        "Вероятность и статистика" to "Вер.",
    )
    private val lessonTopics = listOf(
        "Повторение пройденного материала",
        "Контрольная работа",
        "Лабораторная работа",
        "Практическое занятие",
        "Устный опрос",
        "Решение задач",
        "Самостоятельная работа",
        "Проектная работа",
        "Диагностическая работа",
        "Зачёт",
    )
    private val homeworkTexts = listOf(
        "§ 12, задачи 1–8",
        "Подготовить сообщение по теме",
        "Выполнить упражнения 45–52",
        "Прочитать главу 5, составить конспект",
        "Решить задачи из сборника № 120–125",
        "Подготовиться к контрольной работе",
        "Оформить отчёт по лабораторной",
        "Выучить правило и выполнить письменное задание",
    )

    fun seed(database: SchoolDatabase) {
        database.schoolDatabaseQueries.transaction {
            seedInternal(database)
        }
    }

    private fun seedInternal(database: SchoolDatabase) {
        val q = database.schoolDatabaseQueries

        q.insertSeedRoles()

        listOf(
            "Обычный урок",
            "Лабораторная работа",
            "Контрольная работа",
            "Консультация",
            "Практикум",
        ).forEach { q.insertLessonTypeCrud(it) }

        q.insertAcademicYearCrud(
            year_name = "2025/2026",
            start_date = "2025-09-01",
            end_date = "2026-05-31",
            is_current = true,
        )
        val yearId = 1L

        listOf(
            Triple("1 четверть", "2025-09-01", "2025-10-31"),
            Triple("2 четверть", "2025-11-01", "2025-12-29"),
            Triple("3 четверть", "2026-01-12", "2026-03-31"),
            Triple("4 четверть", "2026-04-01", "2026-05-31"),
        ).forEachIndexed { index, (name, start, end) ->
            q.insertPeriodCrud(
                academic_year_id = yearId,
                period_number = (index + 1).toLong(),
                period_name = name,
                period_type = "quarter",
                start_date = start,
                end_date = end,
            )
        }

        subjects.forEach { (name, short) ->
            q.insertSubjectCrud(subject_name = name, short_name = short)
        }

        repeat(ROOM_COUNT) { index ->
            val num = index + 1
            val building = buildings[num % buildings.size]
            val floor = (num % 4) + 1
            val roomNumber = "$floor${(num % 30 + 1).toString().padStart(2, '0')}"
            val capacity = 20 + (num % 16)
            q.insertRoomCrud(room_number = roomNumber, building = building, capacity = capacity.toLong())
        }

        val adminHash = PasswordHasher.hashPassword("admin123")
        val teacherHash = PasswordHasher.hashPassword("teacher123")
        val studentHash = PasswordHasher.hashPassword("student123")
        val parentHash = PasswordHasher.hashPassword("parent123")

        data class DemoUser(
            val surname: String,
            val name: String,
            val patronymic: String?,
            val phone: String,
            val email: String,
            val login: String,
            val hash: String,
            val roleId: Long,
        )

        val demoUsers = listOf(
            DemoUser("Администратор", "Системный", null, "+79990000000", "admin@school.local", "admin", adminHash, 1L),
            DemoUser("Иванова", "Мария", "Петровна", "+79990000001", "ivanova@school.local", "teacher", teacherHash, 2L),
            DemoUser("Петров", "Алексей", "Сергеевич", "+79990000002", "petrov@school.local", "petrov.as", teacherHash, 2L),
            DemoUser("Смирнов", "Илья", "Андреевич", "+79991111111", "smirnov@school.local", "student", studentHash, 3L),
            DemoUser("Кузнецова", "Анна", "Игоревна", "+79990000004", "kuznetsova@school.local", "kuznetsova.ai", studentHash, 3L),
            DemoUser("Орлова", "София", "Дмитриевна", "+79993333333", "orlova@school.local", "orlova.sd", studentHash, 3L),
            DemoUser("Кузнецова", "Елена", "Игоревна", "+79992222222", "parent.kuznetsova@school.local", "parent", parentHash, 4L),
        )
        demoUsers.forEach { user ->
            q.insertAuthUserIgnore(
                user_surname = user.surname,
                user_name = user.name,
                patronymic_user = user.patronymic,
                phone_user = user.phone,
                email_user = user.email,
                login = user.login,
                password_hash = user.hash,
                role_id = user.roleId,
                is_active = true,
            )
        }

        val allTeacherUserIds = listOf(2L, 3L) + (8L..30L).toList()
        (8L..30L).forEach { userId ->
            val index = (userId - 8).toInt()
            val female = index % 3 != 0
            val surname = surnames[(index + 7) % surnames.size]
            val name = if (female) femaleNames[index % femaleNames.size] else maleNames[index % maleNames.size]
            val patronymic = if (female) patronymicsFemale[index % patronymicsFemale.size] else patronymicsMale[index % patronymicsMale.size]
            val login = "teacher${userId.toString().padStart(2, '0')}"
            q.insertAuthUserIgnore(
                user_surname = surname,
                user_name = name,
                patronymic_user = patronymic,
                phone_user = "+79${(90000010 + userId).toString().padStart(8, '0')}",
                email_user = "$login@school.local",
                login = login,
                password_hash = teacherHash,
                role_id = 2L,
                is_active = true,
            )
        }
        allTeacherUserIds.forEach { userId ->
            q.insertTeacherCrud(user_id = userId)
        }
        val teacherIds = (1L..TEACHER_COUNT.toLong()).toList()

        val classDefs = listOf(
            Triple(10, "А", 1L),
            Triple(10, "Б", 2L),
            Triple(9, "А", 3L),
            Triple(9, "Б", 4L),
            Triple(8, "А", 5L),
            Triple(8, "Б", 6L),
            Triple(7, "А", 7L),
            Triple(7, "Б", 8L),
            Triple(6, "А", 9L),
            Triple(6, "Б", 10L),
        )
        val classIds = mutableListOf<Long>()
        val studyGroupIds = mutableListOf<Long>()
        classDefs.forEachIndexed { index, (parallel, letter, teacherId) ->
            q.insertClassCrud(
                academic_year_id = yearId,
                parallel = parallel.toLong(),
                class_letter = letter,
                class_teacher_id = teacherId,
            )
            val classId = (index + 1).toLong()
            classIds += classId
            val groupName = "$parallel$letter"
            q.insertStudyGroupCrud(class_id = classId, group_name = groupName, subgroup_no = 1L)
            studyGroupIds += (index + 1).toLong()
        }

        classIds.forEach { classId ->
            val subjectCount = 8
            subjects.take(subjectCount).forEachIndexed { subjectIndex, _ ->
                val subjectId = (subjectIndex + 1).toLong()
                val hours = 2L + (subjectIndex % 3)
                q.insertClassSubjectCrud(class_id = classId, subject_id = subjectId, hours_per_week = hours)
            }
        }

        studyGroupIds.forEachIndexed { groupIndex, groupId ->
            val teacherId = teacherIds[groupIndex % teacherIds.size]
            subjects.take(5).forEachIndexed { subjectIndex, _ ->
                q.insertTeacherAssignmentCrud(
                    teacher_id = teacherId,
                    study_group_id = groupId,
                    subject_id = (subjectIndex + 1).toLong(),
                )
            }
        }

        val studentUserIds = mutableListOf<Long>()
        studentUserIds += listOf(4L, 5L, 6L)

        repeat(STUDENT_COUNT - 3) { index ->
            val n = index + 4
            val female = index % 2 == 0
            val surname = surnames[(index + 20) % surnames.size]
            val name = if (female) femaleNames[index % femaleNames.size] else maleNames[index % maleNames.size]
            val patronymic = if (female) patronymicsFemale[index % patronymicsFemale.size] else patronymicsMale[index % patronymicsMale.size]
            val login = "student${n.toString().padStart(3, '0')}"
            q.insertAuthUserIgnore(
                user_surname = surname,
                user_name = name,
                patronymic_user = patronymic,
                phone_user = "+79${(91000000 + n).toString().padStart(8, '0')}",
                email_user = "$login@school.local",
                login = login,
                password_hash = studentHash,
                role_id = 3L,
                is_active = true,
            )
            studentUserIds += (31L + index)
        }

        val studentIds = mutableListOf<Long>()
        studentUserIds.forEachIndexed { index, userId ->
            val female = index % 2 == 0
            val birthYear = 2010 + (index % 6)
            val birthMonth = (index % 12) + 1
            val birthDay = (index % 27) + 1
            val birthDate = "%04d-%02d-%02d".format(birthYear, birthMonth, birthDay)
            val address = "${streets[index % streets.size]}, ${(index % 80) + 1}"
            val parentPhone = "+79${(92000000 + index).toString().padStart(8, '0')}"
            q.insertStudentCrud(
                user_id = userId,
                gender = if (female) "Ж" else "М",
                birth_date = birthDate,
                address_student = address,
                parent_phone = if (index == 1) "+79992222222" else parentPhone,
                has_social_benefits = index % 11 == 0,
            )
            val studentId = (index + 1).toLong()
            studentIds += studentId
            val classId = classIds[index / 10]
            q.insertStudentEnrollmentCrud(
                student_id = studentId,
                class_id = classId,
                enrolled_from = "2025-09-01",
            )
        }

        q.insertBellScheduleCrud(
            schedule_name = "Основной режим звонков",
            parallel_from = 1L,
            parallel_to = 11L,
            is_default = true,
        )
        val bellTimes = listOf(
            "08:30" to "09:15",
            "09:25" to "10:10",
            "10:25" to "11:10",
            "11:20" to "12:05",
            "12:15" to "13:00",
            "13:10" to "13:55",
            "14:05" to "14:50",
            "14:55" to "15:40",
        )
        bellTimes.forEachIndexed { index, (start, end) ->
            q.insertBellPeriodCrud(
                bell_schedule_id = 1L,
                lesson_number = (index + 1).toLong(),
                start_time = start,
                end_time = end,
            )
        }

        q.insertScheduleVersionCrud(
            period_id = 3L,
            version_name = "Основное расписание 3 четверти",
            effective_from = "2026-01-12",
            effective_to = null,
            is_active = true,
        )

        val slotIds = mutableListOf<Long>()
        var slotCounter = 0L
        for (weekday in 1..5) {
            for (lesson in 1..2) {
                slotCounter += 1
                q.insertTimetableSlotCrud(
                    schedule_version_id = 1L,
                    weekday = weekday.toLong(),
                    lesson_number = lesson.toLong(),
                    bell_period_id = lesson.toLong(),
                )
                slotIds += slotCounter
            }
        }

        val cellIds = mutableListOf<Long>()
        var cellCounter = 0
        outer@ for ((groupIndex, groupId) in studyGroupIds.withIndex()) {
            for ((slotIndex, slotId) in slotIds.withIndex()) {
                if (cellCounter >= TIMETABLE_CELL_COUNT) break@outer
                val subjectId = ((groupIndex + slotIndex) % subjects.size + 1).toLong()
                val teacherId = teacherIds[(groupIndex + slotIndex) % teacherIds.size]
                val roomId = ((groupIndex * 7 + slotIndex) % ROOM_COUNT + 1).toLong()
                val subjectName = subjects[(subjectId - 1).toInt()].first
                q.insertTimetableCellCrud(
                    timetable_slot_id = slotId,
                    study_group_id = groupId,
                    subject_id = subjectId,
                    teacher_id = teacherId,
                    room_id = roomId,
                    event_type = if (subjectId == 5L) "lab" else "regular",
                    cell_note = subjectName,
                    week_parity = "every",
                )
                cellCounter += 1
                cellIds += cellCounter.toLong()
            }
        }

        repeat(SUBGROUP_MEMBERSHIP_COUNT) { index ->
            val studentId = studentIds[index % studentIds.size]
            val groupId = studyGroupIds[index % studyGroupIds.size]
            val subjectId = (index % subjects.size + 1).toLong()
            q.insertStudentSubgroupMembershipCrud(
                student_id = studentId,
                study_group_id = groupId,
                subject_id = subjectId,
                valid_from = "2025-09-01",
                valid_to = null,
            )
        }

        val replacementKinds = listOf("teacher", "cancel", "room")
        repeat(SCHEDULE_REPLACEMENT_COUNT) { index ->
            val cellId = cellIds[index % cellIds.size]
            val day = (index % 28) + 1
            val date = "2026-06-${day.toString().padStart(2, '0')}"
            val kind = replacementKinds[index % replacementKinds.size]
            val replTeacher = if (kind == "teacher") teacherIds[(index + 1) % teacherIds.size] else null
            val replSubject = if (kind == "teacher") ((index % subjects.size) + 1).toLong() else null
            val replRoom = if (kind != "cancel") ((index % ROOM_COUNT) + 1).toLong() else null
            q.insertScheduleReplacementCrud(
                replacement_date = date,
                timetable_cell_id = cellId,
                replacement_teacher_id = replTeacher,
                replacement_subject_id = replSubject,
                room_id = replRoom,
                replacement_kind = kind,
                created_by = 1L,
                sync_status = if (index % 5 == 0) "pending" else "synced",
            )
        }

        seedLessonInstances(q, cellIds, studentIds, classIds)
    }

    private fun seedLessonInstances(
        q: com.example.s_app.database.SchoolDatabaseQueries,
        cellIds: List<Long>,
        studentIds: List<Long>,
        classIds: List<Long>,
    ) {
        val juneDates = listOf(
            "2026-06-01", "2026-06-02", "2026-06-03", "2026-06-04", "2026-06-05",
            "2026-06-08", "2026-06-09", "2026-06-10", "2026-06-11", "2026-06-12",
            "2026-06-15", "2026-06-16", "2026-06-17",
        )
        val algebraCellId = cellIds.firstOrNull() ?: 1L

        classIds.forEachIndexed { classIndex, _ ->
            val classStudents = studentIds.filterIndexed { studentIndex, _ -> studentIndex / 10 == classIndex }
            juneDates.forEachIndexed { dateIndex, date ->
                classStudents.forEachIndexed { studentIndex, studentId ->
                    val present = rnd.nextInt(100) > 8
                    val grade = if (present && rnd.nextInt(100) > 15) (3 + rnd.nextInt(3)).toLong() else null
                    val topic = lessonTopics[(dateIndex + studentIndex) % lessonTopics.size]
                    val homework = if (dateIndex % 3 == 0) homeworkTexts[(dateIndex + classIndex) % homeworkTexts.size] else null
                    q.insertLessonInstanceCrud(
                        timetable_cell_id = cellIds[(classIndex + dateIndex) % cellIds.size],
                        lesson_type_id = if (grade == 5L) 3L else 1L,
                        lesson_date = date,
                        lesson_topic = topic,
                        student_id = studentId,
                        grade_value = grade,
                        attendance_value = present,
                        grade_comment = when {
                            !present && rnd.nextInt(100) > 50 -> "Болезнь"
                            !present -> "Семейные обстоятельства"
                            grade != null && grade >= 4 -> "Хорошая работа"
                            else -> null
                        },
                        description_homework = homework,
                        due_date_homework = homework?.let { shiftDate(date, 2) },
                        sync_status = if (rnd.nextInt(100) > 85) "pending" else "synced",
                    )
                }
            }
        }

        studentIds.take(10).forEach { studentId ->
            repeat(5) {
                q.insertLessonInstanceCrud(
                    timetable_cell_id = algebraCellId,
                    lesson_type_id = 1L,
                    lesson_date = "2026-06-10",
                    lesson_topic = "Квадратные уравнения",
                    student_id = studentId,
                    grade_value = null,
                    attendance_value = false,
                    grade_comment = "Болезнь",
                    description_homework = null,
                    due_date_homework = null,
                    sync_status = "synced",
                )
            }
        }

        studentIds.filterIndexed { index, _ -> index == 1 }.forEach { studentId ->
            repeat(3) {
                q.insertLessonInstanceCrud(
                    timetable_cell_id = algebraCellId,
                    lesson_type_id = 1L,
                    lesson_date = "2026-06-15",
                    lesson_topic = "Квадратные уравнения",
                    student_id = studentId,
                    grade_value = null,
                    attendance_value = false,
                    grade_comment = "Семейные обстоятельства",
                    description_homework = null,
                    due_date_homework = null,
                    sync_status = "pending",
                )
            }
        }
    }

    private fun shiftDate(isoDate: String, days: Int): String {
        val parts = isoDate.split("-").map { it.toInt() }
        var y = parts[0]
        var m = parts[1]
        var d = parts[2] + days
        fun daysInMonth(year: Int, month: Int) = when (month) {
            2 -> 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        while (d > daysInMonth(y, m)) {
            d -= daysInMonth(y, m)
            m += 1
            if (m > 12) { m = 1; y += 1 }
        }
        return "%04d-%02d-%02d".format(y, m, d)
    }
}

fun SchoolDatabase.seedBulkData() {
    SchoolDatabaseBulkSeed.seed(this)
}

fun SchoolDatabase.seedInitialData() {
    seedBulkData()
}
