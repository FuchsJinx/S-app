package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

class AdminSqlService(
    private val database: SqlSchoolDatabase,
) {
    fun directorySummary(): AdminDirectorySummary {
        val queries = database.schoolDatabaseQueries
        return AdminDirectorySummary(
            users = queries.selectAllUsers().executeAsList().size,
            students = queries.countStudents().executeAsOne().toInt(),
            teachers = queries.selectAllTeachers().executeAsList().size,
            classes = queries.selectAllClasses().executeAsList().size,
            subjects = queries.selectAllSubjects().executeAsList().size,
            rooms = queries.selectAllRooms().executeAsList().size,
            scheduleVersions = queries.countScheduleVersions().executeAsOne().toInt(),
        )
    }

    fun directoryClassRows(): List<DirectoryClassRow> =
        database.schoolDatabaseQueries.selectDirectoryClassRows().executeAsList().map { row ->
            val teacher = formatTeacher(row.teacher_surname, row.teacher_name, row.teacher_patronymic)
            DirectoryClassRow(
                id = row.class_id,
                classLabel = "${row.parallel}${row.class_letter}",
                parallel = row.parallel.toInt(),
                classLetter = row.class_letter,
                parallelLabel = "${row.parallel} класс",
                studentsCount = row.students_count.toInt(),
                studentsLabel = "${row.students_count} уч.",
                classTeacherId = row.class_teacher_id,
                classTeacher = teacher,
                roomLabel = "Каб. ${row.room_number}",
            )
        }

    fun directoryStudentRows(): List<DirectoryStudentRow> =
        database.schoolDatabaseQueries.selectDirectoryStudentRows().executeAsList().map { row ->
            val classLabel = if (row.parallel != null && row.class_letter != null) {
                "${row.parallel}${row.class_letter}"
            } else {
                "—"
            }
            DirectoryStudentRow(
                id = row.student_id,
                userId = row.user_id,
                surname = row.user_surname,
                name = row.user_name,
                patronymic = row.patronymic_user,
                fullName = formatFullName(row.user_surname, row.user_name, row.patronymic_user),
                login = row.login,
                classId = row.class_id,
                classLabel = classLabel,
                email = row.email_user,
                phone = row.phone_user.orEmpty(),
                birthDate = row.birth_date,
                gender = row.gender,
                address = row.address_student,
                parentPhone = row.parent_phone,
                hasSocialBenefits = row.has_social_benefits,
            )
        }

    fun directoryTeacherRows(): List<DirectoryTeacherRow> =
        database.schoolDatabaseQueries.selectDirectoryTeacherRows().executeAsList().map { row ->
            DirectoryTeacherRow(
                id = row.teacher_id,
                userId = row.user_id,
                surname = row.user_surname,
                name = row.user_name,
                patronymic = row.patronymic_user,
                fullName = formatFullName(row.user_surname, row.user_name, row.patronymic_user),
                email = row.email_user,
                phone = row.phone_user.orEmpty(),
                login = row.login,
            )
        }

    fun directorySubjectRows(): List<DirectorySubjectRow> =
        database.schoolDatabaseQueries.selectAllSubjects().executeAsList().map { row ->
            DirectorySubjectRow(
                id = row.subject_id,
                name = row.subject_name,
                shortName = row.short_name,
            )
        }

    fun teacherOptions(): List<DirectoryTeacherOption> =
        database.schoolDatabaseQueries.selectTeacherOptions().executeAsList().map { row ->
            DirectoryTeacherOption(
                id = row.teacher_id,
                label = formatTeacher(row.user_surname, row.user_name, row.patronymic_user),
            )
        }

    fun classOptions(): List<DirectoryClassOption> =
        database.schoolDatabaseQueries.selectAllClasses().executeAsList().map { row ->
            DirectoryClassOption(
                id = row.class_id,
                label = "${row.parallel}${row.class_letter}",
            )
        }

    fun createClass(input: ClassDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        val academicYearId = queries.selectCurrentAcademicYear().executeAsOneOrNull()?.academic_year_id
            ?: return DirectoryCrudResult.Error("Не найден текущий учебный год")
        if (input.classLetter.isBlank()) return DirectoryCrudResult.Error("Укажите букву класса")
        if (input.parallel !in 1..11) return DirectoryCrudResult.Error("Параллель должна быть от 1 до 11")

        return runCatching {
            queries.transaction {
                queries.insertClassCrud(
                    academic_year_id = academicYearId,
                    parallel = input.parallel.toLong(),
                    class_letter = input.classLetter.trim().uppercase(),
                    class_teacher_id = input.classTeacherId,
                )
                val classId = queries.selectMaxClassId().executeAsOne().class_id
                    ?: error("Не удалось получить ID класса")
                val classLabel = "${input.parallel}${input.classLetter.trim().uppercase()}"
                queries.insertStudyGroupCrud(
                    class_id = classId,
                    group_name = classLabel,
                    subgroup_no = 1L,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать класс") }
    }

    fun updateClass(classId: Long, input: ClassDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.classLetter.isBlank()) return DirectoryCrudResult.Error("Укажите букву класса")
        return runCatching {
            queries.updateClassCrud(
                parallel = input.parallel.toLong(),
                class_letter = input.classLetter.trim().uppercase(),
                class_teacher_id = input.classTeacherId,
                class_id = classId,
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить класс") }
    }

    fun deleteClass(classId: Long): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        val students = queries.countStudentsInClass(classId).executeAsOne()
        if (students > 0L) return DirectoryCrudResult.Error("Нельзя удалить класс с учениками")
        val timetable = queries.countTimetableCellsByClass(classId).executeAsOne()
        if (timetable > 0L) return DirectoryCrudResult.Error("Нельзя удалить класс с расписанием")

        return runCatching {
            queries.transaction {
                queries.deleteClassSubjectsByClassId(classId)
                queries.deleteStudyGroupsByClassId(classId)
                queries.deleteClassCrud(classId)
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить класс") }
    }

    fun createStudent(input: StudentDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.surname.isBlank() || input.name.isBlank()) {
            return DirectoryCrudResult.Error("Укажите фамилию и имя")
        }
        if (input.classId == null) return DirectoryCrudResult.Error("Выберите класс")

        val login = input.login.trim().ifBlank { buildUniqueLogin(input.surname, input.name) }
        if (queries.selectUserIdByLogin(login).executeAsOneOrNull() != null) {
            return DirectoryCrudResult.Error("Логин уже занят")
        }
        val password = input.password.ifBlank { DEFAULT_STUDENT_PASSWORD }
        val enrolledFrom = queries.selectCurrentAcademicYear().executeAsOneOrNull()?.start_date ?: "2026-09-01"
        val phoneNorm = normalizePhoneForDb(input.phone)
        val parentNorm = normalizePhoneForDb(input.parentPhone.ifBlank { input.phone })

        return runCatching {
            queries.transaction {
                queries.insertAuthUserIgnore(
                    user_surname = input.surname.trim(),
                    user_name = input.name.trim(),
                    patronymic_user = input.patronymic?.trim(),
                    phone_user = phoneNorm.ifBlank { null },
                    email_user = input.email.ifBlank { "$login@school.local" },
                    login = login,
                    password_hash = PasswordHasher.hashPassword(password),
                    role_id = 3L,
                    is_active = true,
                )
                val userId = queries.selectUserIdByLogin(login).executeAsOne()
                queries.insertStudentCrud(
                    user_id = userId,
                    gender = input.gender.ifBlank { "—" },
                    birth_date = input.birthDate.ifBlank { "2010-01-01" },
                    address_student = input.address.ifBlank { "—" },
                    parent_phone = parentNorm.ifBlank { phoneNorm },
                    has_social_benefits = input.hasSocialBenefits,
                )
                val studentId = queries.selectStudentIdByUserId(userId).executeAsOne()
                queries.insertStudentEnrollmentCrud(
                    student_id = studentId,
                    class_id = input.classId,
                    enrolled_from = enrolledFrom,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать ученика") }
    }

    fun updateStudent(studentId: Long, userId: Long, input: StudentDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.surname.isBlank() || input.name.isBlank()) {
            return DirectoryCrudResult.Error("Укажите фамилию и имя")
        }
        val loginError = resolveLoginForUpdate(queries, userId, input.login)
        if (loginError != null) return loginError
        val resolvedLogin = queries.selectUserLoginById(userId).executeAsOneOrNull()
            ?: return DirectoryCrudResult.Error("Пользователь не найден")
        val loginToSave = input.login.trim().ifBlank { resolvedLogin }
        val phoneNorm = normalizePhoneForDb(input.phone)
        val parentNorm = normalizePhoneForDb(input.parentPhone.ifBlank { input.phone })

        return runCatching {
            queries.transaction {
                queries.updateUserCrud(
                    user_surname = input.surname.trim(),
                    user_name = input.name.trim(),
                    patronymic_user = input.patronymic?.trim(),
                    phone_user = phoneNorm.ifBlank { null },
                    email_user = input.email.ifBlank { "$userId@school.local" },
                    login = loginToSave,
                    user_id = userId,
                )
                applyPasswordUpdate(queries, userId, input.password)
                queries.updateStudentCrud(
                    gender = input.gender.ifBlank { "—" },
                    birth_date = input.birthDate.ifBlank { "2010-01-01" },
                    address_student = input.address.ifBlank { "—" },
                    parent_phone = parentNorm.ifBlank { phoneNorm },
                    has_social_benefits = input.hasSocialBenefits,
                    student_id = studentId,
                )
                if (input.classId != null) {
                    queries.updateStudentEnrollmentClass(
                        class_id = input.classId,
                        student_id = studentId,
                    )
                }
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить ученика") }
    }

    fun deleteStudent(studentId: Long, userId: Long): DirectoryCrudResult =
        runCatching {
            database.schoolDatabaseQueries.transaction {
                val queries = database.schoolDatabaseQueries
                queries.deleteLessonInstancesByStudent(studentId)
                queries.deleteStudentSubgroupMemberships(studentId)
                queries.deleteStudentEnrollments(studentId)
                queries.deleteStudentCrud(studentId)
                queries.deleteUserCrud(userId)
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить ученика") }

    fun createTeacher(input: TeacherDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.surname.isBlank() || input.name.isBlank()) {
            return DirectoryCrudResult.Error("Укажите фамилию и имя")
        }
        val login = input.login.trim().ifBlank { buildUniqueLogin(input.surname, input.name) }
        if (queries.selectUserIdByLogin(login).executeAsOneOrNull() != null) {
            return DirectoryCrudResult.Error("Логин уже занят")
        }
        val password = input.password.ifBlank { DEFAULT_TEACHER_PASSWORD }
        val phoneNorm = normalizePhoneForDb(input.phone)

        return runCatching {
            queries.transaction {
                queries.insertAuthUserIgnore(
                    user_surname = input.surname.trim(),
                    user_name = input.name.trim(),
                    patronymic_user = input.patronymic?.trim(),
                    phone_user = phoneNorm.ifBlank { null },
                    email_user = input.email.ifBlank { "$login@school.local" },
                    login = login,
                    password_hash = PasswordHasher.hashPassword(password),
                    role_id = 2L,
                    is_active = true,
                )
                val userId = queries.selectUserIdByLogin(login).executeAsOne()
                queries.insertTeacherCrud(user_id = userId)
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать учителя") }
    }

    fun updateTeacher(userId: Long, input: TeacherDirectoryInput): DirectoryCrudResult {
        if (input.surname.isBlank() || input.name.isBlank()) {
            return DirectoryCrudResult.Error("Укажите фамилию и имя")
        }
        val queries = database.schoolDatabaseQueries
        val loginError = resolveLoginForUpdate(queries, userId, input.login)
        if (loginError != null) return loginError
        val resolvedLogin = queries.selectUserLoginById(userId).executeAsOneOrNull()
            ?: return DirectoryCrudResult.Error("Пользователь не найден")
        val loginToSave = input.login.trim().ifBlank { resolvedLogin }
        val phoneNorm = normalizePhoneForDb(input.phone)

        return runCatching {
            queries.transaction {
                queries.updateUserCrud(
                    user_surname = input.surname.trim(),
                    user_name = input.name.trim(),
                    patronymic_user = input.patronymic?.trim(),
                    phone_user = phoneNorm.ifBlank { null },
                    email_user = input.email.ifBlank { "$userId@school.local" },
                    login = loginToSave,
                    user_id = userId,
                )
                applyPasswordUpdate(queries, userId, input.password)
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить учителя") }
    }

    fun deleteTeacher(teacherId: Long, userId: Long): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (queries.countClassesByTeacher(teacherId).executeAsOne() > 0L) {
            return DirectoryCrudResult.Error("Нельзя удалить классного руководителя")
        }
        return runCatching {
            queries.transaction {
                queries.deleteTeacherCrud(teacherId)
                queries.deleteUserCrud(userId)
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить учителя") }
    }

    fun createSubject(input: SubjectDirectoryInput): DirectoryCrudResult {
        if (input.name.isBlank() || input.shortName.isBlank()) {
            return DirectoryCrudResult.Error("Укажите название и сокращение")
        }
        return runCatching {
            database.schoolDatabaseQueries.insertSubjectCrud(
                subject_name = input.name.trim(),
                short_name = input.shortName.trim(),
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать предмет") }
    }

    fun updateSubject(subjectId: Long, input: SubjectDirectoryInput): DirectoryCrudResult {
        if (input.name.isBlank() || input.shortName.isBlank()) {
            return DirectoryCrudResult.Error("Укажите название и сокращение")
        }
        return runCatching {
            database.schoolDatabaseQueries.updateSubjectCrud(
                subject_name = input.name.trim(),
                short_name = input.shortName.trim(),
                subject_id = subjectId,
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить предмет") }
    }

    fun deleteSubject(subjectId: Long): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (queries.countClassSubjectsBySubject(subjectId).executeAsOne() > 0L) {
            return DirectoryCrudResult.Error("Нельзя удалить предмет, привязанный к классам")
        }
        return runCatching {
            queries.deleteSubjectCrud(subjectId)
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить предмет") }
    }

    fun directoryPeriodRows(): List<DirectoryPeriodRow> =
        database.schoolDatabaseQueries.selectDirectoryPeriodRows().executeAsList().map { row ->
            DirectoryPeriodRow(
                id = row.period_id,
                periodNumber = row.period_number.toInt(),
                periodName = row.period_name,
                periodType = row.period_type,
                startDate = row.start_date,
                endDate = row.end_date,
            )
        }

    fun createPeriod(input: PeriodDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        val academicYearId = queries.selectCurrentAcademicYear().executeAsOneOrNull()?.academic_year_id
            ?: return DirectoryCrudResult.Error("Не найден текущий учебный год")
        if (input.periodName.isBlank()) return DirectoryCrudResult.Error("Укажите название периода")
        return runCatching {
            queries.insertPeriodCrud(
                academic_year_id = academicYearId,
                period_number = input.periodNumber.toLong(),
                period_name = input.periodName.trim(),
                period_type = input.periodType.trim().ifBlank { "quarter" },
                start_date = input.startDate.trim(),
                end_date = input.endDate.trim(),
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать период") }
    }

    fun updatePeriod(periodId: Long, input: PeriodDirectoryInput): DirectoryCrudResult {
        if (input.periodName.isBlank()) return DirectoryCrudResult.Error("Укажите название периода")
        return runCatching {
            database.schoolDatabaseQueries.updatePeriodCrud(
                period_number = input.periodNumber.toLong(),
                period_name = input.periodName.trim(),
                period_type = input.periodType.trim().ifBlank { "quarter" },
                start_date = input.startDate.trim(),
                end_date = input.endDate.trim(),
                period_id = periodId,
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить период") }
    }

    fun deletePeriod(periodId: Long): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (queries.countScheduleVersionsByPeriod(periodId).executeAsOne() > 0L) {
            return DirectoryCrudResult.Error("Нельзя удалить период с версиями расписания")
        }
        return runCatching {
            queries.deletePeriodCrud(periodId)
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить период") }
    }

    fun directoryScheduleVersionRows(): List<DirectoryScheduleVersionRow> =
        database.schoolDatabaseQueries.selectDirectoryScheduleVersionRows().executeAsList().map { row ->
            DirectoryScheduleVersionRow(
                id = row.schedule_version_id,
                periodId = row.period_id,
                periodLabel = row.period_name,
                versionName = row.version_name,
                effectiveFrom = row.effective_from,
                effectiveTo = row.effective_to,
                isActive = row.is_active,
            )
        }

    fun periodOptions(): List<DirectoryPeriodOption> =
        database.schoolDatabaseQueries.selectPeriodOptions().executeAsList().map { row ->
            DirectoryPeriodOption(
                id = row.period_id,
                label = row.period_name,
            )
        }

    fun createScheduleVersion(input: ScheduleVersionDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.versionName.isBlank()) return DirectoryCrudResult.Error("Укажите название версии")
        return runCatching {
            queries.transaction {
                if (input.isActive) {
                    queries.deactivateAllScheduleVersionsCrud()
                }
                queries.insertScheduleVersionCrud(
                    period_id = input.periodId,
                    version_name = input.versionName.trim(),
                    effective_from = input.effectiveFrom.trim(),
                    effective_to = input.effectiveTo?.trim()?.ifBlank { null },
                    is_active = input.isActive,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать версию расписания") }
    }

    fun updateScheduleVersion(versionId: Long, input: ScheduleVersionDirectoryInput): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (input.versionName.isBlank()) return DirectoryCrudResult.Error("Укажите название версии")
        return runCatching {
            queries.transaction {
                if (input.isActive) {
                    queries.deactivateAllScheduleVersionsCrud()
                }
                queries.updateScheduleVersionCrud(
                    period_id = input.periodId,
                    version_name = input.versionName.trim(),
                    effective_from = input.effectiveFrom.trim(),
                    effective_to = input.effectiveTo?.trim()?.ifBlank { null },
                    is_active = input.isActive,
                    schedule_version_id = versionId,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить версию расписания") }
    }

    fun deleteScheduleVersion(versionId: Long): DirectoryCrudResult {
        val queries = database.schoolDatabaseQueries
        if (queries.countTimetableSlotsByVersion(versionId).executeAsOne() > 0L) {
            return DirectoryCrudResult.Error("Нельзя удалить версию с ячейками расписания")
        }
        return runCatching {
            queries.deleteScheduleVersionCrud(versionId)
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить версию расписания") }
    }

    fun directoryReplacementRows(): List<DirectoryReplacementRow> =
        database.schoolDatabaseQueries.selectDirectoryReplacementRows().executeAsList().map { row ->
            DirectoryReplacementRow(
                id = row.replacement_id,
                replacementDate = row.replacement_date,
                groupName = row.group_name,
                lessonNumber = row.lesson_number.toInt(),
                originalSubject = row.original_subject,
                originalTeacherSurname = row.original_teacher_surname,
                replacementSubject = row.replacement_subject,
                replacementTeacherSurname = row.replacement_teacher_surname,
                replacementRoom = row.replacement_room,
                replacementKind = row.replacement_kind,
                timetableCellId = row.timetable_cell_id,
                replacementTeacherId = row.replacement_teacher_id,
                replacementSubjectId = row.replacement_subject_id,
                roomId = row.room_id,
            )
        }

    fun timetableCellOptions(): List<DirectoryTimetableCellOption> =
        database.schoolDatabaseQueries.selectTimetableCellOptions().executeAsList().map { row ->
            val day = weekdayLabel(row.weekday.toInt())
            DirectoryTimetableCellOption(
                id = row.timetable_cell_id,
                label = "${row.group_name} · $day · ${row.lesson_number} пара · ${row.subject_name}",
            )
        }

    fun subjectOptions(): List<DirectorySubjectOption> =
        database.schoolDatabaseQueries.selectSubjectOptions().executeAsList().map { row ->
            DirectorySubjectOption(id = row.subject_id, label = row.subject_name)
        }

    fun roomOptions(): List<DirectoryRoomOption> {
        val rows = database.schoolDatabaseQueries.selectAllRooms().executeAsList()
            .distinctBy { it.room_id }
        val options = rows.map { row ->
            DirectoryRoomOption(
                id = row.room_id,
                label = "${row.building}, каб. ${row.room_number}",
            )
        }
        val duplicateLabels = options.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
        return options.map { option ->
            if (option.label in duplicateLabels) {
                option.copy(label = "${option.label} · №${option.id}")
            } else {
                option
            }
        }
    }

    fun studyGroupOptions(): List<DirectoryStudyGroupOption> =
        database.schoolDatabaseQueries.selectStudyGroupOptions().executeAsList().map { row ->
            DirectoryStudyGroupOption(
                id = row.study_group_id,
                label = "${row.parallel}${row.class_letter} · ${row.group_name}",
                groupName = row.group_name,
            )
        }

    fun roleOptions(): List<DirectoryRoleOption> =
        database.schoolDatabaseQueries.selectAllRoles().executeAsList().map { row ->
            DirectoryRoleOption(id = row.role_id, label = row.role_name)
        }

    fun directoryRoomRows(): List<DirectoryRoomRow> =
        database.schoolDatabaseQueries.selectDirectoryRoomRows().executeAsList().map { row ->
            DirectoryRoomRow(
                id = row.room_id,
                roomNumber = row.room_number,
                building = row.building,
                capacity = row.capacity.toInt(),
            )
        }

    fun directoryAcademicYearRows(): List<DirectoryAcademicYearRow> =
        database.schoolDatabaseQueries.selectAllAcademicYears().executeAsList().map { row ->
            DirectoryAcademicYearRow(
                id = row.academic_year_id,
                yearName = row.year_name,
                startDate = row.start_date,
                endDate = row.end_date,
                isCurrent = row.is_current,
            )
        }

    fun directoryUserRows(): List<DirectoryUserRow> =
        database.schoolDatabaseQueries.selectDirectoryUserRows().executeAsList().map { row ->
            DirectoryUserRow(
                id = row.user_id,
                fullName = formatFullName(row.user_surname, row.user_name, row.patronymic_user),
                login = row.login,
                email = row.email_user,
                phone = row.phone_user.orEmpty(),
                roleId = row.role_id,
                roleName = row.role_name,
                isActive = row.is_active,
            )
        }

    fun directoryRoleRows(): List<DirectoryRoleRow> =
        database.schoolDatabaseQueries.selectAllRoles().executeAsList().map { row ->
            DirectoryRoleRow(id = row.role_id, roleName = row.role_name)
        }

    fun directoryClassSubjectRows(): List<DirectoryClassSubjectRow> =
        database.schoolDatabaseQueries.selectDirectoryClassSubjectRows().executeAsList().map { row ->
            DirectoryClassSubjectRow(
                id = row.class_subject_id,
                classId = row.class_id,
                classLabel = "${row.parallel}${row.class_letter}",
                subjectId = row.subject_id,
                subjectName = row.subject_name,
                hoursPerWeek = row.hours_per_week.toInt(),
            )
        }

    fun directoryTeacherAssignmentRows(): List<DirectoryTeacherAssignmentRow> =
        database.schoolDatabaseQueries.selectDirectoryTeacherAssignmentRows().executeAsList().map { row ->
            DirectoryTeacherAssignmentRow(
                id = row.assignment_id,
                teacherId = row.teacher_id,
                teacherName = formatTeacher(row.user_surname, row.user_name, row.patronymic_user),
                groupName = row.group_name,
                classLabel = "${row.parallel}${row.class_letter}",
                subjectName = row.subject_name,
                studyGroupId = row.study_group_id,
                subjectId = row.subject_id,
            )
        }

    fun directoryBellScheduleRows(): List<DirectoryBellScheduleRow> =
        database.schoolDatabaseQueries.selectAllBellSchedules().executeAsList().map { row ->
            DirectoryBellScheduleRow(
                id = row.bell_schedule_id,
                scheduleName = row.schedule_name,
                parallelFrom = row.parallel_from.toInt(),
                parallelTo = row.parallel_to.toInt(),
                isDefault = row.is_default,
            )
        }

    fun createRoom(input: RoomDirectoryInput): DirectoryCrudResult {
        if (input.roomNumber.isBlank()) return DirectoryCrudResult.Error("Укажите номер кабинета")
        return runCatching {
            database.schoolDatabaseQueries.insertRoomCrud(
                room_number = input.roomNumber.trim(),
                building = input.building.trim().ifBlank { "Корпус 1" },
                capacity = input.capacity.toLong(),
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать кабинет") }
    }

    fun updateRoom(roomId: Long, input: RoomDirectoryInput): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.updateRoomCrud(
            room_number = input.roomNumber.trim(),
            building = input.building.trim().ifBlank { "Корпус 1" },
            capacity = input.capacity.toLong(),
            room_id = roomId,
        )
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить кабинет") }

    fun deleteRoom(roomId: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteRoomCrud(roomId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить кабинет") }

    fun createAcademicYear(input: AcademicYearDirectoryInput): DirectoryCrudResult {
        validateDateRange(input.startDate, input.endDate, "начала", "окончания")?.let {
            return DirectoryCrudResult.Error(it)
        }
        return runCatching {
            database.schoolDatabaseQueries.transaction {
                if (input.isCurrent) {
                    database.schoolDatabaseQueries.deactivateAllAcademicYearsCrud()
                }
                database.schoolDatabaseQueries.insertAcademicYearCrud(
                    year_name = input.yearName.trim(),
                    start_date = input.startDate,
                    end_date = input.endDate,
                    is_current = input.isCurrent,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать учебный год") }
    }

    fun updateAcademicYear(yearId: Long, input: AcademicYearDirectoryInput): DirectoryCrudResult {
        validateDateRange(input.startDate, input.endDate, "начала", "окончания")?.let {
            return DirectoryCrudResult.Error(it)
        }
        return runCatching {
            database.schoolDatabaseQueries.transaction {
                if (input.isCurrent) {
                    database.schoolDatabaseQueries.deactivateAllAcademicYearsCrud()
                }
                database.schoolDatabaseQueries.updateAcademicYearCrud(
                    year_name = input.yearName.trim(),
                    start_date = input.startDate,
                    end_date = input.endDate,
                    is_current = input.isCurrent,
                    academic_year_id = yearId,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить учебный год") }
    }

    fun deleteAcademicYear(yearId: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteAcademicYearCrud(yearId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить учебный год") }

    fun updateUserRole(userId: Long, roleId: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.updateUserRoleCrud(role_id = roleId, user_id = userId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось изменить роль") }

    fun createClassSubject(input: ClassSubjectDirectoryInput): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.insertClassSubjectCrud(
            class_id = input.classId,
            subject_id = input.subjectId,
            hours_per_week = input.hoursPerWeek.toLong(),
        )
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось добавить нагрузку") }

    fun updateClassSubject(id: Long, hoursPerWeek: Int): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.updateClassSubjectCrud(
            hours_per_week = hoursPerWeek.toLong(),
            class_subject_id = id,
        )
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить нагрузку") }

    fun deleteClassSubject(id: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteClassSubjectCrud(id)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить нагрузку") }

    fun createTeacherAssignment(input: TeacherAssignmentDirectoryInput): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.insertTeacherAssignmentCrud(
            teacher_id = input.teacherId,
            study_group_id = input.studyGroupId,
            subject_id = input.subjectId,
        )
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать назначение") }

    fun deleteTeacherAssignment(id: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteTeacherAssignmentCrud(id)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить назначение") }

    fun createBellSchedule(input: BellScheduleDirectoryInput): DirectoryCrudResult = runCatching {
        if (input.isDefault) {
            database.schoolDatabaseQueries.clearAllDefaultBellSchedules()
        }
        database.schoolDatabaseQueries.insertBellScheduleCrud(
            schedule_name = input.scheduleName.trim(),
            parallel_from = input.parallelFrom.toLong(),
            parallel_to = input.parallelTo.toLong(),
            is_default = input.isDefault,
        )
        val scheduleId = database.schoolDatabaseQueries.selectLastBellScheduleId().executeAsOne()
        syncActiveTimetableWithBellSchedule(scheduleId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать расписание звонков") }

    fun updateBellSchedule(id: Long, input: BellScheduleDirectoryInput): DirectoryCrudResult = runCatching {
        if (input.isDefault) {
            database.schoolDatabaseQueries.clearDefaultBellSchedulesExcept(id)
        }
        database.schoolDatabaseQueries.updateBellScheduleCrud(
            schedule_name = input.scheduleName.trim(),
            parallel_from = input.parallelFrom.toLong(),
            parallel_to = input.parallelTo.toLong(),
            is_default = input.isDefault,
            bell_schedule_id = id,
        )
        syncActiveTimetableWithBellSchedule(id)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить расписание звонков") }

    fun deleteBellSchedule(id: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteBellScheduleCrud(id)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить расписание звонков") }

    fun directoryBellPeriodRows(scheduleId: Long): List<DirectoryBellPeriodRow> =
        database.schoolDatabaseQueries.selectBellPeriods(scheduleId).executeAsList().map { row ->
            DirectoryBellPeriodRow(
                id = row.bell_period_id,
                scheduleId = row.bell_schedule_id,
                lessonNumber = row.lesson_number.toInt(),
                startTime = row.start_time,
                endTime = row.end_time,
            )
        }

    fun createBellPeriod(input: BellPeriodDirectoryInput): DirectoryCrudResult = runCatching {
        val start = normalizeTimeForDb(input.startTime)
        val end = normalizeTimeForDb(input.endTime)
        database.schoolDatabaseQueries.insertBellPeriodCrud(
            bell_schedule_id = input.scheduleId,
            lesson_number = input.lessonNumber.toLong(),
            start_time = start,
            end_time = end,
        )
        syncActiveTimetableWithBellSchedule(input.scheduleId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось добавить звонок") }

    fun updateBellPeriod(id: Long, input: BellPeriodDirectoryInput): DirectoryCrudResult = runCatching {
        val start = normalizeTimeForDb(input.startTime)
        val end = normalizeTimeForDb(input.endTime)
        database.schoolDatabaseQueries.updateBellPeriodCrud(
            lesson_number = input.lessonNumber.toLong(),
            start_time = start,
            end_time = end,
            bell_period_id = id,
        )
        syncActiveTimetableWithBellSchedule(input.scheduleId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить звонок") }

    fun deleteBellPeriod(id: Long, scheduleId: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteBellPeriodCrud(id)
        syncActiveTimetableWithBellSchedule(scheduleId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить звонок") }

    fun resolveDefaultBellScheduleId(): Long? =
        database.schoolDatabaseQueries.selectDefaultBellScheduleId().executeAsOneOrNull()
            ?: database.schoolDatabaseQueries.selectAllBellSchedules().executeAsList().firstOrNull()?.bell_schedule_id

    fun syncActiveTimetableWithBellSchedule(bellScheduleId: Long) {
        if (bellScheduleId != resolveDefaultBellScheduleId()) return
        val queries = database.schoolDatabaseQueries
        val versionId = queries.selectActiveScheduleVersion().executeAsOneOrNull()?.schedule_version_id ?: return
        queries.selectBellPeriods(bellScheduleId).executeAsList().forEach { period ->
            queries.updateTimetableSlotBellPeriodByVersionAndLesson(
                bell_period_id = period.bell_period_id,
                schedule_version_id = versionId,
                lesson_number = period.lesson_number,
            )
        }
    }

    fun loadBellTimeLabels(bellScheduleId: Long? = resolveDefaultBellScheduleId()): Map<Int, String> {
        val scheduleId = bellScheduleId ?: return emptyMap()
        return database.schoolDatabaseQueries.selectBellPeriods(scheduleId).executeAsList()
            .associate { row ->
                row.lesson_number.toInt() to formatTimeRangeLabel(row.start_time, row.end_time)
            }
            .filterValues { it.isNotBlank() }
    }

    fun activeScheduleVersion(): DirectoryScheduleVersionRow? =
        directoryScheduleVersionRows().firstOrNull { it.isActive }

    fun loadTimetableEditorRows(versionId: Long): List<TimetableEditorRow> =
        database.schoolDatabaseQueries.selectTimetableEditorByVersion(versionId).executeAsList().map { row ->
            TimetableEditorRow(
                cellId = row.timetable_cell_id,
                weekday = row.weekday.toInt(),
                lessonNumber = row.lesson_number.toInt(),
                timeLabel = formatTimeRange(row.start_time, row.end_time, row.lesson_number),
                studyGroupId = row.study_group_id,
                groupName = row.group_name,
                subjectId = row.subject_id,
                subjectName = row.subject_name,
                teacherId = row.teacher_id,
                teacherName = formatTeacher(row.user_surname, row.user_name, row.patronymic_user),
                roomId = row.room_id,
                roomLabel = "${row.building}, ${row.room_number}",
                weekParity = WeekParityMode.fromDbValue(row.week_parity),
                cellNote = row.cell_note,
            )
        }

    fun saveTimetableCell(cellId: Long?, input: TimetableCellInput): DirectoryCrudResult {
        if (input.lessonNumber !in 1..8) return DirectoryCrudResult.Error("Номер пары: от 1 до 8")
        if (input.weekday !in 1..6) return DirectoryCrudResult.Error("День недели: от 1 (пн) до 6 (сб)")
        val excludeCellId = cellId ?: 0L
        val parityDb = input.weekParity.dbValue
        val conflict = database.schoolDatabaseQueries.selectTimetableCellConflict(
            schedule_version_id = input.versionId,
            weekday = input.weekday.toLong(),
            lesson_number = input.lessonNumber.toLong(),
            timetable_cell_id = excludeCellId,
            teacher_id = input.teacherId,
            room_id = input.roomId,
            value_ = parityDb,
            week_parity = parityDb,
        ).executeAsOneOrNull()
        if (conflict != null) {
            val sameTeacher = conflict.teacher_id == input.teacherId
            val resource = if (sameTeacher) "преподаватель" else "кабинет"
            return DirectoryCrudResult.Error(
                "Конфликт: $resource занят в это время (${conflict.group_name}, ${conflict.subject_name})",
            )
        }
        return runCatching {
            val queries = database.schoolDatabaseQueries
            val slotId = queries.selectTimetableSlotId(
                schedule_version_id = input.versionId,
                weekday = input.weekday.toLong(),
                lesson_number = input.lessonNumber.toLong(),
            ).executeAsOneOrNull()
                ?: run {
                    val bellScheduleId = resolveDefaultBellScheduleId() ?: 1L
                    val bellPeriodId = queries.selectBellPeriodIdByLessonNumber(
                        bell_schedule_id = bellScheduleId,
                        lesson_number = input.lessonNumber.toLong(),
                    ).executeAsOneOrNull() ?: 1L
                    queries.insertTimetableSlotCrud(
                        schedule_version_id = input.versionId,
                        weekday = input.weekday.toLong(),
                        lesson_number = input.lessonNumber.toLong(),
                        bell_period_id = bellPeriodId,
                    )
                    queries.selectTimetableSlotId(
                        schedule_version_id = input.versionId,
                        weekday = input.weekday.toLong(),
                        lesson_number = input.lessonNumber.toLong(),
                    ).executeAsOne()
                }
            val note = input.cellNote?.trim()?.ifBlank { null }
            if (cellId == null) {
                queries.insertTimetableCellCrud(
                    timetable_slot_id = slotId,
                    study_group_id = input.studyGroupId,
                    subject_id = input.subjectId,
                    teacher_id = input.teacherId,
                    room_id = input.roomId,
                    event_type = "regular",
                    cell_note = note,
                    week_parity = input.weekParity.dbValue,
                )
            } else {
                queries.updateTimetableCellCrud(
                    study_group_id = input.studyGroupId,
                    subject_id = input.subjectId,
                    teacher_id = input.teacherId,
                    room_id = input.roomId,
                    event_type = "regular",
                    cell_note = note,
                    week_parity = input.weekParity.dbValue,
                    timetable_cell_id = cellId,
                )
            }
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось сохранить урок") }
    }

    fun deleteTimetableCell(cellId: Long): DirectoryCrudResult = runCatching {
        database.schoolDatabaseQueries.deleteTimetableCellCrud(cellId)
        DirectoryCrudResult.Success
    }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить урок") }

    private fun formatTimeRange(start: String?, end: String?, lessonNumber: Long): String {
        if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
            return "${start.take(5)} - ${end.take(5)}"
        }
        return when (lessonNumber.toInt()) {
            1 -> "08:30 - 09:15"
            2 -> "09:25 - 10:10"
            3 -> "10:25 - 11:10"
            4 -> "11:20 - 12:05"
            5 -> "12:15 - 13:00"
            else -> "—"
        }
    }

    fun createReplacement(input: ReplacementDirectoryInput): DirectoryCrudResult {
        if (input.replacementDate.isBlank()) return DirectoryCrudResult.Error("Укажите дату замены")
        return runCatching {
            database.schoolDatabaseQueries.insertScheduleReplacementCrud(
                replacement_date = input.replacementDate.trim(),
                timetable_cell_id = input.timetableCellId,
                replacement_teacher_id = input.replacementTeacherId,
                replacement_subject_id = input.replacementSubjectId,
                room_id = input.roomId,
                replacement_kind = input.replacementKind.trim().ifBlank { "replace" },
                created_by = 1L,
                sync_status = "pending",
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось создать замену") }
    }

    fun updateReplacement(replacementId: Long, input: ReplacementDirectoryInput): DirectoryCrudResult {
        if (input.replacementDate.isBlank()) return DirectoryCrudResult.Error("Укажите дату замены")
        return runCatching {
            database.schoolDatabaseQueries.updateScheduleReplacementCrud(
                replacement_date = input.replacementDate.trim(),
                timetable_cell_id = input.timetableCellId,
                replacement_teacher_id = input.replacementTeacherId,
                replacement_subject_id = input.replacementSubjectId,
                room_id = input.roomId,
                replacement_kind = input.replacementKind.trim().ifBlank { "replace" },
                replacement_id = replacementId,
            )
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось обновить замену") }
    }

    fun deleteReplacement(replacementId: Long): DirectoryCrudResult =
        runCatching {
            database.schoolDatabaseQueries.deleteScheduleReplacementCrud(replacementId)
            DirectoryCrudResult.Success
        }.getOrElse { DirectoryCrudResult.Error(it.message ?: "Не удалось удалить замену") }

    private fun resolveLoginForUpdate(
        queries: com.example.s_app.database.SchoolDatabaseQueries,
        userId: Long,
        login: String,
    ): DirectoryCrudResult.Error? {
        val trimmedLogin = login.trim()
        if (trimmedLogin.isBlank()) return null
        return validateLoginChange(queries, userId, trimmedLogin)
    }

    private fun validateLoginChange(
        queries: com.example.s_app.database.SchoolDatabaseQueries,
        userId: Long,
        login: String,
    ): DirectoryCrudResult.Error? {
        val trimmedLogin = login.trim()
        if (trimmedLogin.isBlank()) return DirectoryCrudResult.Error("Укажите логин")
        val existing = queries.selectUserIdByLogin(trimmedLogin).executeAsOneOrNull()
        return if (existing != null && existing != userId) {
            DirectoryCrudResult.Error("Логин уже занят")
        } else {
            null
        }
    }

    private fun applyPasswordUpdate(
        queries: com.example.s_app.database.SchoolDatabaseQueries,
        userId: Long,
        password: String,
    ) {
        if (password.isNotBlank()) {
            queries.updateUserPasswordCrud(
                password_hash = PasswordHasher.hashPassword(password),
                user_id = userId,
            )
        }
    }

    private fun buildUniqueLogin(surname: String, name: String): String {
        val base = transliterate(surname) + "." + transliterate(name).take(1)
        val queries = database.schoolDatabaseQueries
        var candidate = base.lowercase()
        var suffix = 1
        while (queries.selectUserIdByLogin(candidate).executeAsOneOrNull() != null) {
            candidate = "${base.lowercase()}$suffix"
            suffix++
        }
        return candidate
    }

    private fun transliterate(value: String): String {
        val map = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d",
            'е' to "e", 'ё' to "e", 'ж' to "zh", 'з' to "z", 'и' to "i",
            'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
            'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t",
            'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts", 'ч' to "ch",
            'ш' to "sh", 'щ' to "sch", 'ъ' to "", 'ы' to "y", 'ь' to "",
            'э' to "e", 'ю' to "yu", 'я' to "ya",
        )
        return value.lowercase().map { map[it] ?: it.toString() }.joinToString("")
            .filter { it.isLetterOrDigit() }
    }

    private fun formatFullName(surname: String, name: String, patronymic: String?): String =
        listOf(surname, name, patronymic).filterNotNull().joinToString(" ")

    private fun formatTeacher(surname: String?, name: String?, patronymic: String?): String {
        if (surname.isNullOrBlank() || name.isNullOrBlank()) return "—"
        val nameInitial = name.firstOrNull()?.uppercaseChar()?.toString() ?: ""
        val patronymicInitial = patronymic?.firstOrNull()?.uppercaseChar()?.toString().orEmpty()
        val initials = buildString {
            if (nameInitial.isNotEmpty()) append(nameInitial).append('.')
            if (patronymicInitial.isNotEmpty()) append(patronymicInitial).append('.')
        }
        return "$surname $initials".trim()
    }

    private fun weekdayLabel(weekday: Int): String = when (weekday) {
        1 -> "Пн"
        2 -> "Вт"
        3 -> "Ср"
        4 -> "Чт"
        5 -> "Пт"
        6 -> "Сб"
        else -> weekday.toString()
    }

    companion object {
        const val DEFAULT_STUDENT_PASSWORD = "student123"
        const val DEFAULT_TEACHER_PASSWORD = "teacher123"
    }
}
