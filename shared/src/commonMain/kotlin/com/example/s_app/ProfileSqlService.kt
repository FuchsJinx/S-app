package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

data class UserProfileDetails(
    val fullName: String,
    val login: String,
    val roleTitle: String,
    val email: String,
    val phone: String,
    val isActive: Boolean,
    val classLabel: String?,
    val teacherId: Long?,
    val studentId: Long?,
)

sealed class PasswordChangeResult {
    data object Success : PasswordChangeResult()
    data class Error(val message: String) : PasswordChangeResult()
}

class ProfileSqlService(
    private val database: SqlSchoolDatabase,
) {
    fun loadProfile(login: String): UserProfileDetails? {
        val row = database.schoolDatabaseQueries
            .selectUserProfileByLogin(login)
            .executeAsOneOrNull() ?: return null

        val fullName = listOf(row.user_surname, row.user_name, row.patronymic_user)
            .filterNotNull()
            .joinToString(" ")

        val roleTitle = when (row.role_id) {
            1L -> UserRole.Admin.title
            2L -> UserRole.Teacher.title
            3L -> UserRole.Student.title
            4L -> UserRole.Parent.title
            else -> "Пользователь"
        }

        val classLabel = if (row.parallel != null && row.class_letter != null) {
            "${row.parallel}${row.class_letter}"
        } else {
            null
        }

        return UserProfileDetails(
            fullName = fullName,
            login = row.login,
            roleTitle = roleTitle,
            email = row.email_user.orEmpty(),
            phone = row.phone_user.orEmpty(),
            isActive = row.is_active,
            classLabel = classLabel,
            teacherId = row.teacher_id,
            studentId = row.student_id,
        )
    }

    fun changePassword(login: String, currentPassword: String, newPassword: String): PasswordChangeResult {
        if (newPassword.length < 6) {
            return PasswordChangeResult.Error("Новый пароль должен быть не короче 6 символов")
        }
        val queries = database.schoolDatabaseQueries
        val user = queries.selectAuthUser(login).executeAsOneOrNull()
            ?: return PasswordChangeResult.Error("Пользователь не найден")
        if (!PasswordHasher.verifyPassword(currentPassword, user.password_hash)) {
            return PasswordChangeResult.Error("Текущий пароль указан неверно")
        }
        queries.updateUserPasswordCrud(
            password_hash = PasswordHasher.hashPassword(newPassword),
            user_id = user.user_id,
        )
        return PasswordChangeResult.Success
    }
}
