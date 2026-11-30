package com.pbschool.routine.security

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class AdminSessionState(
    val isLoggedIn: Boolean = false,
    val adminUsername: String? = null,
    val sessionToken: String? = null,
    val loginTimestamp: Long = 0L
)

class AdminSessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pb_school_admin_session", Context.MODE_PRIVATE)

    private val _sessionState = MutableStateFlow(loadInitialState())
    val sessionState: StateFlow<AdminSessionState> = _sessionState.asStateFlow()

    private fun loadInitialState(): AdminSessionState {
        val token = prefs.getString(KEY_SESSION_TOKEN, null)
        val username = prefs.getString(KEY_USERNAME, null)
        val ts = prefs.getLong(KEY_LOGIN_TS, 0L)
        return AdminSessionState(
            isLoggedIn = !token.isNullOrBlank() && !username.isNullOrBlank(),
            adminUsername = username,
            sessionToken = token,
            loginTimestamp = ts
        )
    }

    fun startSession(username: String) {
        val token = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_SESSION_TOKEN, token)
            .putString(KEY_USERNAME, username)
            .putLong(KEY_LOGIN_TS, now)
            .apply()
        _sessionState.value = AdminSessionState(
            isLoggedIn = true,
            adminUsername = username,
            sessionToken = token,
            loginTimestamp = now
        )
    }

    fun logout() {
        prefs.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_USERNAME)
            .remove(KEY_LOGIN_TS)
            .apply()
        _sessionState.value = AdminSessionState(isLoggedIn = false)
    }

    companion object {
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_USERNAME = "admin_username"
        private const val KEY_LOGIN_TS = "login_timestamp"
    }
}
