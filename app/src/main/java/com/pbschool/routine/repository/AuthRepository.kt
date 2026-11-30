package com.pbschool.routine.repository

import com.pbschool.routine.database.AdminAccount
import com.pbschool.routine.database.AdminAccountDao
import com.pbschool.routine.security.AdminSessionManager
import com.pbschool.routine.security.PasswordHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AuthRepository(
    private val adminDao: AdminAccountDao,
    private val sessionManager: AdminSessionManager
) {
    val sessionState = sessionManager.sessionState

    fun observeHasAdminAccount(): Flow<Boolean> =
        adminDao.observeAdmin().map { it != null }

    suspend fun hasAdminAccount(): Boolean = adminDao.getAdmin() != null

    suspend fun getAdminUsername(): String? = adminDao.getAdmin()?.username

    suspend fun createAdminAccount(username: String, password: String): Result<Unit> {
        val cleanUser = username.trim()
        if (cleanUser.length < 3) {
            return Result.failure(IllegalArgumentException("Username must be at least 3 characters."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(password, salt)
        adminDao.insert(
            AdminAccount(
                username = cleanUser,
                passwordHash = hash,
                passwordSalt = salt
            )
        )
        sessionManager.startSession(cleanUser)
        return Result.success(Unit)
    }

    suspend fun login(username: String, password: String): Result<Unit> {
        val admin = adminDao.getAdmin()
            ?: return Result.failure(IllegalStateException("No School Admin account exists yet."))
        if (!admin.username.equals(username.trim(), ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Invalid School Admin username."))
        }
        val ok = PasswordHasher.verifyPassword(password, admin.passwordSalt, admin.passwordHash)
        if (!ok) {
            return Result.failure(IllegalArgumentException("Incorrect password."))
        }
        sessionManager.startSession(admin.username)
        return Result.success(Unit)
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        val admin = adminDao.getAdmin()
            ?: return Result.failure(IllegalStateException("No School Admin account exists."))
        if (!PasswordHasher.verifyPassword(currentPassword, admin.passwordSalt, admin.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        adminDao.update(
            admin.copy(
                passwordHash = newHash,
                passwordSalt = newSalt,
                updatedAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    fun logout() {
        sessionManager.logout()
    }
}
