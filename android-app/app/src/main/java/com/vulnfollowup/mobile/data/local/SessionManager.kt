package com.vulnfollowup.mobile.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vulnfollowup_secure_session"
)

data class UserSession(
    val accessToken: String,
    val userId: Int,
    val username: String,
    val fullName: String,
    val role: String,
    val email: String? = null,
    val isOfflineDemo: Boolean = false
) {
    val canWrite: Boolean
        get() = role == "ADMIN" || role == "ANALYST"

    val isAdmin: Boolean
        get() = role == "ADMIN"

    val displayFullName: String
        get() {
            val trimmed = fullName.trim()
            val isGeneric = trimmed.isBlank() ||
                trimmed.equals(username, ignoreCase = true) ||
                trimmed.equals("Admin", ignoreCase = true) ||
                trimmed.equals("Analyst", ignoreCase = true) ||
                trimmed.equals("Viewer", ignoreCase = true)
            if (!isGeneric) return trimmed
            return when (username.lowercase()) {
                "admin_dora" -> "Alejandro Martín"
                "analyst_soc" -> "Elena Silva"
                "auditor_viewer" -> "Carlos Méndez"
                else -> when (role.uppercase()) {
                    "ADMIN" -> "Alejandro Martín"
                    "ANALYST" -> "Elena Silva"
                    else -> "Carlos Méndez"
                }
            }
        }

    val firstName: String
        get() = displayFullName.substringBefore(" ").ifBlank { displayFullName }

    val displayEmail: String
        get() {
            val trimmed = email?.trim()
            if (!trimmed.isNullOrBlank()) return trimmed
            return when (role.uppercase()) {
                "ADMIN" -> "alejandro@empresa.com"
                "ANALYST" -> "elena.silva@empresa.com"
                else -> "carlos.mendez@cliente-fin.com"
            }
        }

    val shortRoleBadge: String
        get() = when (role.uppercase()) {
            "ADMIN" -> "Admin"
            "ANALYST" -> "Analista"
            else -> "Lector"
        }

    val settingsRoleLabel: String
        get() = when (role.uppercase()) {
            "ADMIN" -> "Rol: Administrador"
            "ANALYST" -> "Rol: Analista"
            else -> "Rol: Lector"
        }
}

/**
 * Manages authenticated JWT session state via Jetpack DataStore Preferences
 * and exposes synchronous token lookup for OkHttp's AuthInterceptor.
 * Note: Clearing the active JWT session on logout intentionally leaves the
 * separate encrypted biometric vault intact so users can sign back in with
 * biometrics from the login screen.
 */
class SessionManager(context: Context) {

    private val dataStore = context.applicationContext.sessionDataStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedToken: String? = null

    val sessionFlow: Flow<UserSession?> = dataStore.data.map { prefs ->
        val token = prefs[KEY_TOKEN]
        val username = prefs[KEY_USERNAME]
        val role = prefs[KEY_ROLE]
        cachedToken = token
        if (!token.isNullOrBlank() && !username.isNullOrBlank() && !role.isNullOrBlank()) {
            UserSession(
                accessToken = token,
                userId = prefs[KEY_USER_ID] ?: 0,
                username = username,
                fullName = prefs[KEY_FULL_NAME] ?: username,
                role = role,
                email = prefs[KEY_EMAIL],
                isOfflineDemo = prefs[KEY_IS_OFFLINE_DEMO] ?: false
            )
        } else {
            null
        }
    }

    val sessionState: StateFlow<UserSession?> = sessionFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    fun currentAccessToken(): String? = cachedToken ?: sessionState.value?.accessToken

    suspend fun saveSession(session: UserSession) {
        cachedToken = session.accessToken
        dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = session.accessToken
            prefs[KEY_USER_ID] = session.userId
            prefs[KEY_USERNAME] = session.username
            prefs[KEY_FULL_NAME] = session.fullName
            prefs[KEY_ROLE] = session.role
            if (!session.email.isNullOrBlank()) {
                prefs[KEY_EMAIL] = session.email
            } else {
                prefs.remove(KEY_EMAIL)
            }
            prefs[KEY_IS_OFFLINE_DEMO] = session.isOfflineDemo
        }
    }

    suspend fun clearSession() {
        cachedToken = null
        dataStore.edit { it.clear() }
    }

    fun clearSessionAsync() {
        cachedToken = null
        scope.launch { clearSession() }
    }

    companion object {
        private val KEY_TOKEN = stringPreferencesKey("jwt_access_token")
        private val KEY_USER_ID = intPreferencesKey("user_id")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_FULL_NAME = stringPreferencesKey("full_name")
        private val KEY_ROLE = stringPreferencesKey("rbac_role")
        private val KEY_EMAIL = stringPreferencesKey("user_email")
        private val KEY_IS_OFFLINE_DEMO = booleanPreferencesKey("is_offline_demo")
    }
}
