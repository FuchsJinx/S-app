package com.example.s_app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedCommonTest {

    @Test
    fun sqlSchemaContainsCoreTables() {
        assertEquals("SchoolDatabase", SchoolSqlDelightSchema.databaseName)
        assertTrue("users" in SchoolSqlDelightSchema.tableNames)
        assertTrue("timetable_cells" in SchoolSqlDelightSchema.tableNames)
        assertTrue("lesson_instances" in SchoolSqlDelightSchema.tableNames)
        assertEquals(23, SchoolSqlDelightSchema.tableNames.size)
    }

    @Test
    fun authRestrictsModulesByRole() {
        val app = SchoolApp.createDemo()
        val student = app.auth.authenticate("student", "student123")

        assertNotNull(student)
        assertTrue(ModuleKey.Schedule in student.modules)
        assertTrue(ModuleKey.Admin !in student.modules)
    }

    @Test
    fun authenticateWithLoginAndPassword() {
        val app = SchoolApp.createDemo()

        val teacherSession = app.auth.authenticate("teacher", "teacher123")
        val invalidSession = app.auth.authenticate("teacher", "wrong")
        val parentSession = app.auth.authenticate("parent", "parent123")

        assertNotNull(teacherSession)
        assertTrue(ModuleKey.Journal in teacherSession.modules)
        assertEquals(null, invalidSession)
        assertNotNull(parentSession)
        assertEquals(UserRole.Parent, parentSession.user.role)
        assertEquals("student-2", parentSession.user.linkedPersonId)
        assertTrue(parentSession.user.linkedStudents.isNotEmpty())
        assertEquals(2L, parentSession.user.linkedStudents.first().studentId)
    }

    @Test
    fun teacherCanUpdateJournalAndCreateSyncOperation() {
        val app = SchoolApp.createDemo()
        val lessonDate = pastLessonDateForTests()

        app.journalSql.upsertJournalEntry(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            grade = 5L,
            attendance = true,
            comment = "Контрольная работа",
            homework = null,
        )

        val saved = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        val entry = saved.entries[1L to lessonDate]
        assertEquals(5L, entry?.gradeValue)
        assertTrue(app.sync.status().pendingOperations > 0)
    }

    @Test
    fun journalAbsenceAppearsInAbsencesAndAttendance() {
        val app = SchoolApp.createDemo()
        val lessonDate = pastLessonDateForTests()

        app.journalSql.markJournalAbsence(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            comment = "Болезнь",
        )

        val journal = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        val entry = journal.entries[1L to lessonDate]
        assertEquals(false, entry?.attendanceValue)

        val absences = app.journalSql.loadAbsences(startDate = lessonDate, endDate = lessonDate)
        assertTrue(absences.any { it.studentId == 1L && it.lessonDate == lessonDate })

        val parts = lessonDate.split("-").map { it.toInt() }
        val grid = app.attendanceSql.loadMonthlyGrid(1, parts[1], parts[0])
        assertTrue((grid.missedCounts[1L to parts[2]] ?: 0) >= 1)

        val dayDetail = app.attendanceSql.loadDayDetail(1, 1L, lessonDate)
        assertTrue(dayDetail.lessons.any { !it.present })
    }

    private fun pastLessonDateForTests(): String {
        val app = SchoolApp.createDemo()
        val weekdays = app.journalSql.loadScheduledWeekdays(1, 1)
        var date = todayIsoDate()
        repeat(21) {
            if (!isFutureDate(date) && isoWeekdayMonFirst(date) in weekdays) return date
            date = shiftIsoDate(date, -1)
        }
        return "2026-06-09"
    }

    private fun shiftIsoDate(isoDate: String, days: Int): String {
        val parts = isoDate.split("-").map { it.toInt() }
        var y = parts[0]
        var m = parts[1]
        var d = parts[2] + days
        while (d < 1) {
            m -= 1
            if (m < 1) {
                m = 12
                y -= 1
            }
            d += if (m == 2) 28 else if (m in listOf(4, 6, 9, 11)) 30 else 31
        }
        while (d > daysInMonth(y, m)) {
            d -= daysInMonth(y, m)
            m += 1
            if (m > 12) {
                m = 1
                y += 1
            }
        }
        return "%04d-%02d-%02d".format(y, m, d)
    }

    @Test
    fun syncPreservesLocalGradeAfterSecondSync() {
        val app = SchoolApp.createDemo()
        val lessonDate = pastLessonDateForTests()

        app.journalSql.upsertJournalEntry(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            grade = 5L,
            attendance = true,
            comment = "Первый sync",
            homework = null,
        )
        app.sync.synchronize()
        val afterFirst = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        assertEquals(5L, afterFirst.entries[1L to lessonDate]?.gradeValue)

        app.journalSql.upsertJournalEntry(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            grade = 4L,
            attendance = true,
            comment = "Второй sync",
            homework = null,
        )
        app.sync.synchronize()
        val afterSecond = app.journalSql.loadJournal(startDate = lessonDate, endDate = lessonDate)
        assertEquals(4L, afterSecond.entries[1L to lessonDate]?.gradeValue)
    }

    @Test
    fun syncFlushesPendingOperations() {
        val app = SchoolApp.createDemo()
        val lessonDate = pastLessonDateForTests()

        app.journalSql.upsertJournalEntry(
            classId = 1L,
            subjectId = 1L,
            studentId = 1L,
            date = lessonDate,
            grade = 4L,
            attendance = true,
            comment = "Ответ у доски",
            homework = null,
        )

        val status = app.sync.synchronize()

        assertEquals(0, status.pendingOperations)
        assertEquals(0, app.sync.status().pendingOperations)
    }

    @Test
    fun reportsUseJournalData() {
        val app = SchoolApp.createDemo()
        val performance = app.analyticsSql.classPerformance()
        val adminSummary = app.adminSql.directorySummary()

        assertTrue(performance.isNotEmpty())
        assertTrue(performance.any { it.gradeCount > 0 })
        assertTrue(adminSummary.users >= 100)
        assertTrue(adminSummary.students >= 100)
        assertTrue(adminSummary.rooms >= 100)
    }

    @Test
    fun demoAccountsStoreHashedPasswordsInDatabase() {
        val app = SchoolApp.createDemo()
        val queries = app.sqlDatabase.schoolDatabaseQueries
        val demoAccounts = listOf(
            "admin" to "admin123",
            "teacher" to "teacher123",
            "petrov.as" to "teacher123",
            "student" to "student123",
            "kuznetsova.ai" to "student123",
            "orlova.sd" to "student123",
            "parent" to "parent123",
        )
        demoAccounts.forEach { (login, password) ->
            val user = queries.selectAuthUser(login).executeAsOne()
            assertTrue(PasswordHasher.verifyPassword(password, user.password_hash))
            assertTrue(!user.password_hash.contains(password))
        }
    }

    @Test
    fun profileCanChangePassword() {
        val app = SchoolApp.createDemo()
        val result = app.profileSql.changePassword("admin", "admin123", "admin-new-123")
        assertTrue(result is PasswordChangeResult.Success)
        assertNotNull(app.auth.authenticate("admin", "admin-new-123"))
        app.profileSql.changePassword("admin", "admin-new-123", "admin123")
    }

    @Test
    fun passwordHasherHashesAndVerifiesPassword() {
        val password = "demo"
        val hash = PasswordHasher.hashPassword(password)

        assertTrue(PasswordHasher.verifyPassword(password, hash))
        assertTrue(!PasswordHasher.verifyPassword("wrong", hash))
    }

    @Test
    fun directoryCrudForAllReferenceBooks() {
        val app = SchoolApp.createDemo()
        val admin = app.adminSql

        val subjectResult = admin.createSubject(SubjectDirectoryInput("Информатика", "Инф."))
        assertTrue(subjectResult is DirectoryCrudResult.Success)
        val createdSubject = admin.directorySubjectRows().first { it.name == "Информатика" }
        assertEquals(
            DirectoryCrudResult.Success,
            admin.updateSubject(createdSubject.id, SubjectDirectoryInput("Информатика", "Инф-та")),
        )

        val classResult = admin.createClass(ClassDirectoryInput(9, "В", 1L))
        assertTrue(classResult is DirectoryCrudResult.Success)
        val createdClass = admin.directoryClassRows().first { it.classLabel == "9В" }
        assertEquals(
            DirectoryCrudResult.Success,
            admin.updateClass(createdClass.id, ClassDirectoryInput(9, "В", 2L)),
        )

        val teacherResult = admin.createTeacher(
            TeacherDirectoryInput("Соколов", "Павел", "Игоревич", "sokolov@school.local", "+79994444444", "sokolov.pi"),
        )
        assertTrue(teacherResult is DirectoryCrudResult.Success)
        val createdTeacher = admin.directoryTeacherRows().first { it.login == "sokolov.pi" }
        assertTrue(
            PasswordHasher.verifyPassword(
                AdminSqlService.DEFAULT_TEACHER_PASSWORD,
                app.sqlDatabase.schoolDatabaseQueries.selectAuthUser("sokolov.pi").executeAsOne().password_hash,
            ),
        )
        assertEquals(
            DirectoryCrudResult.Success,
            admin.updateTeacher(
                createdTeacher.userId,
                TeacherDirectoryInput(
                    "Соколов",
                    "Павел",
                    "Игоревич",
                    "sokolov.new@school.local",
                    "+79994444444",
                    "sokolov.pi",
                    password = "new-teacher-pass",
                ),
            ),
        )
        assertTrue(
            PasswordHasher.verifyPassword(
                "new-teacher-pass",
                app.sqlDatabase.schoolDatabaseQueries.selectAuthUser("sokolov.pi").executeAsOne().password_hash,
            ),
        )

        val studentResult = admin.createStudent(
            StudentDirectoryInput(
                surname = "Новиков",
                name = "Артём",
                patronymic = "Сергеевич",
                email = "novikov@school.local",
                phone = "+79995555555",
                birthDate = "2011-03-15",
                gender = "М",
                address = "ул. Лесная, 3",
                parentPhone = "+79996666666",
                hasSocialBenefits = false,
                classId = createdClass.id,
            ),
        )
        assertTrue(studentResult is DirectoryCrudResult.Success)
        val createdStudent = admin.directoryStudentRows().first { it.surname == "Новиков" }
        assertEquals(
            DirectoryCrudResult.Success,
            admin.updateStudent(
                createdStudent.id,
                createdStudent.userId,
                StudentDirectoryInput(
                    surname = "Новиков",
                    name = "Артём",
                    patronymic = "Сергеевич",
                    email = "novikov.new@school.local",
                    phone = "+79995555555",
                    birthDate = "2011-03-15",
                    gender = "М",
                    address = "ул. Лесная, 5",
                    parentPhone = "+79996666666",
                    hasSocialBenefits = true,
                    classId = createdClass.id,
                    login = createdStudent.login,
                ),
            ),
        )

        assertEquals(DirectoryCrudResult.Success, admin.deleteStudent(createdStudent.id, createdStudent.userId))
        assertEquals(DirectoryCrudResult.Success, admin.deleteTeacher(createdTeacher.id, createdTeacher.userId))
        assertEquals(DirectoryCrudResult.Success, admin.deleteClass(createdClass.id))
        assertEquals(DirectoryCrudResult.Success, admin.deleteSubject(createdSubject.id))
    }
}
