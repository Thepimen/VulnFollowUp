package com.vulnfollowup.mobile.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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
    val role: String
) {
    val canWrite: Boolean
        get() = role == "ADMIN" || role == "ANALYST"

    val isAdmin: Boolean
        get() = role == "ADMIN"
}

interface SessionStorage {
    fun currentAccessToken(): String?
    suspend fun saveSession(session: UserSession)
    suspend fun clearSession()
}

/**
 * Manages authenticated JWT session state via Jetpack DataStore Preferences
 * and exposes synchronous token lookup for OkHttp's AuthInterceptor.
 */
class SessionManager(context: Context) : SessionStorage {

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
                role = role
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

    override fun currentAccessToken(): String? = cachedToken ?: sessionState.value?.accessToken

    override suspend fun saveSession(session: UserSession) {
        cachedToken = session.accessToken
        dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = session.accessToken
            prefs[KEY_USER_ID] = session.userId
            prefs[KEY_USERNAME] = session.username
            prefs[KEY_FULL_NAME] = session.fullName
            prefs[KEY_ROLE] = session.role
        }
    }

    override suspend fun clearSession() {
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
    }
}
