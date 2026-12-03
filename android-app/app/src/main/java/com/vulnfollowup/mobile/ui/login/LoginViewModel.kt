package com.vulnfollowup.mobile.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vulnfollowup.mobile.data.repository.VulnRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val username: String = "admin_dora",
    val password: String = "AdminDora#2026!",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class LoginViewModel(
    private val repository: VulnRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun applySeedPreset(username: String, password: String) {
        _uiState.update {
            it.copy(username = username, password = password, errorMessage = null)
        }
    }

    fun submitLogin(onSuccess: () -> Unit) {
        val current = _uiState.value
        if (current.username.isBlank() || current.password.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Introduce usuario y contraseña para continuar.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.login(current.username, current.password)
            result.fold(
                onSuccess = {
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
        fun factory(repository: VulnRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LoginViewModel(repository) as T
                }
            }
    }
}
