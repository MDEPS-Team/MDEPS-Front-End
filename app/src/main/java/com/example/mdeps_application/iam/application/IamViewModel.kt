package com.example.mdeps_application.iam.application

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.iam.domain.Credentials
import com.example.mdeps_application.iam.domain.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IamUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val user: User? = null,
    val errorMessage: String? = null,
)

class IamViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(IamUiState())
    val uiState: StateFlow<IamUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeUserProfile().collect { profileUser ->
                if (profileUser != null) {
                    _uiState.update { current ->
                        current.copy(user = profileUser)
                    }
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.login(Credentials(email = email.trim(), password = password))
            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            user = user,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = false,
                            errorMessage = error.message ?: "Sign in failed.",
                        )
                    }
                },
            )
        }
    }

    fun signInWithBiometrics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val storedToken = requireNotNull(authRepository.getToken().first()) { "No stored session." }
                require(storedToken.accessToken.isNotBlank()) { "Stored session is invalid." }
                requireNotNull(authRepository.observeUserProfile().first()) { "No stored profile." }
            }.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            user = user,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = false,
                            errorMessage = error.message ?: "Biometric sign in failed.",
                        )
                    }
                },
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** Limpia el flag de sesión sin borrar el perfil guardado (evita re-entro automático al login). */
    fun endActiveSession() {
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                errorMessage = null,
            )
        }
    }

    fun saveProfileAvatar(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            authRepository.saveProfileAvatarUri(uri.toString())
        }
    }

    companion object {
        fun factory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return IamViewModel(authRepository) as T
                }
            }
    }
}
