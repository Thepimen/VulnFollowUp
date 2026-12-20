package com.vulnfollowup.mobile.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.security.BiometricAuthManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val biometricNotice: String? = null,
    val showEnrollSettingsShortcut: Boolean = false,
    val showHelpSheet: Boolean = false
)

class LoginViewModel(
    private val repository: VulnRepository,
    private val biometricAuthManager: BiometricAuthManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null, biometricNotice = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null, biometricNotice = null) }
    }

    fun setHelpSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showHelpSheet = visible) }
    }

    fun applySeedPreset(emailOrUsername: String, password: String) {
        _uiState.update {
            it.copy(
                username = emailOrUsername,
                password = password,
                errorMessage = null,
                biometricNotice = null,
                showHelpSheet = false
            )
        }
    }

    fun dismissBiometricNotice() {
        _uiState.update { it.copy(biometricNotice = null, showEnrollSettingsShortcut = false) }
    }

    fun onBiometricError(rawMessage: String) {
        if (rawMessage == "NONE_ENROLLED") {
            _uiState.update {
                it.copy(
                    biometricNotice = "No tienes ninguna huella ni rostro configurado en este dispositivo. Actívalo en Ajustes del sistema.",
                    showEnrollSettingsShortcut = true
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    biometricNotice = rawMessage,
                    showEnrollSettingsShortcut = false
                )
            }
        }
    }

    fun onBiometricUnlocked(session: UserSession, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, biometricNotice = null) }
            repository.restoreBiometricSession(session)
            _uiState.update { it.copy(isLoading = false) }
            onSuccess()
        }
    }

    fun submitLogin(onSuccess: () -> Unit) {
        val current = _uiState.value
        if (current.username.isBlank() || current.password.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Introduce tu usuario o email y contraseña para continuar.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, biometricNotice = null) }
            val result = repository.login(current.username, current.password)
            result.fold(
                onSuccess = { session ->
                    biometricAuthManager?.enrollSessionSilentlyIfEligible(session)
                    _uiState.update { s -> s.copy(isLoading = false) }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { s ->
                        s.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "No se pudo iniciar sesión."
                        )
                    }
                }
            )
        }
    }

    companion object {
        fun factory(
            repository: VulnRepository,
            biometricAuthManager: BiometricAuthManager? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LoginViewModel(repository, biometricAuthManager) as T
                }
            }
    }
}
