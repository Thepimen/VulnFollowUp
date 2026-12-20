package com.vulnfollowup.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.security.BiometricAuthManager
import com.vulnfollowup.mobile.security.BiometricCapability
import com.vulnfollowup.mobile.security.BiometricVaultSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val vault: BiometricVaultSnapshot = BiometricVaultSnapshot(),
    val capability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val showSecuritySheet: Boolean = false,
    val showNotificationsSheet: Boolean = false,
    val showRoleInfoSheet: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val cachedCount: Int = 0
)

class SettingsViewModel(
    private val repository: VulnRepository,
    private val biometricAuthManager: BiometricAuthManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(capability = biometricAuthManager.checkCapability())
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            biometricAuthManager.snapshotFlow.collect { snap ->
                _uiState.update {
                    it.copy(
                        vault = snap,
                        capability = biometricAuthManager.checkCapability()
                    )
                }
            }
        }
        refreshCacheCount()
    }

    fun refreshCapability() {
        _uiState.update { it.copy(capability = biometricAuthManager.checkCapability()) }
    }

    fun refreshCacheCount() {
        viewModelScope.launch {
            val res = repository.loadVulnerabilities(null, null, null).getOrNull()
            _uiState.update { it.copy(cachedCount = res?.items?.size ?: it.cachedCount) }
        }
    }

    fun setSecuritySheetVisible(visible: Boolean) {
        if (visible) {
            refreshCapability()
            refreshCacheCount()
        }
        _uiState.update {
            it.copy(
                showSecuritySheet = visible,
                errorMessage = if (!visible) null else it.errorMessage,
                feedbackMessage = if (!visible) null else it.feedbackMessage
            )
        }
    }

    fun setNotificationsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showNotificationsSheet = visible) }
    }

    fun setRoleInfoSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showRoleInfoSheet = visible) }
    }

    fun onDisableBiometrics() {
        viewModelScope.launch {
            biometricAuthManager.vault.disableBiometrics()
            _uiState.update {
                it.copy(
                    feedbackMessage = "Acceso biométrico desactivado y bóveda Keystore eliminada.",
                    errorMessage = null
                )
            }
        }
    }

    fun onBiometricEnrollSuccess() {
        _uiState.update {
            it.copy(
                feedbackMessage = "Acceso biométrico activado y sesión cifrada en Android Keystore.",
                errorMessage = null
            )
        }
    }

    fun onBiometricError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg, feedbackMessage = null) }
    }

    fun onBiometricTestSuccess() {
        _uiState.update {
            it.copy(
                feedbackMessage = "Verificación biométrica superada correctamente.",
                errorMessage = null
            )
        }
    }

    fun toggleLockOnResume(enabled: Boolean) {
        viewModelScope.launch {
            biometricAuthManager.vault.setLockOnResume(enabled)
        }
    }

    fun toggleNotifyCritical(enabled: Boolean) {
        viewModelScope.launch {
            biometricAuthManager.vault.setNotifyCritical(enabled)
        }
    }

    fun toggleNotifyStatus(enabled: Boolean) {
        viewModelScope.launch {
            biometricAuthManager.vault.setNotifyStatus(enabled)
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onLoggedOut()
        }
    }

    companion object {
        fun factory(
            repository: VulnRepository,
            biometricAuthManager: BiometricAuthManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(repository, biometricAuthManager) as T
            }
        }
    }
}
