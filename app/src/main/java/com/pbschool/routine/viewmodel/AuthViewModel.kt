package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.repository.AuthRepository
import com.pbschool.routine.repository.SchoolRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AuthUiState(
    val hasAdminAccount: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isSchoolSetupComplete: Boolean = false,
    val adminUsername: String = "",
    val errorMessage: String? = null,
    val isLoading: Boolean = true
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val schoolRepository: SchoolRepository
) : ViewModel() {

    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AuthUiState> = combine(
        authRepository.observeHasAdminAccount(),
        authRepository.sessionState,
        schoolRepository.observeProfile(),
        _errorMessage
    ) { hasAdmin, session, profile, err ->
        AuthUiState(
            hasAdminAccount = hasAdmin,
            isLoggedIn = session.isLoggedIn,
            isSchoolSetupComplete = profile?.isSetupComplete == true,
            adminUsername = session.adminUsername ?: "",
            errorMessage = err,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthUiState())

    fun clearError() {
        _errorMessage.value = null
    }

    fun registerFirstAdmin(username: String, password: String, confirmPassword: String) {
        if (password != confirmPassword) {
            _errorMessage.value = "Passwords do not match."
            return
        }
        viewModelScope.launch {
            val result = authRepository.createAdminAccount(username, password)
            _errorMessage.value = result.exceptionOrNull()?.message
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            val result = authRepository.login(username, password)
            _errorMessage.value = result.exceptionOrNull()?.message
        }
    }

    fun logout() {
        _errorMessage.value = null
        authRepository.logout()
    }
}
