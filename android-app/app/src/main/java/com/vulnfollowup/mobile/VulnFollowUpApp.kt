package com.vulnfollowup.mobile

import android.app.Application
import com.vulnfollowup.mobile.data.local.SessionManager
import com.vulnfollowup.mobile.data.local.VulnFollowUpDatabase
import com.vulnfollowup.mobile.data.remote.NetworkModule
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.security.BiometricAuthManager

/**
 * Application container providing singletons for SessionManager, BiometricAuthManager,
 * Room DB, Retrofit HTTPS API client, and the Offline-First VulnRepository.
 */
class VulnFollowUpApp : Application() {

    lateinit var sessionManager: SessionManager
        private set

    lateinit var biometricAuthManager: BiometricAuthManager
        private set

    lateinit var repository: VulnRepository
        private set

    override fun onCreate() {
        super.onCreate()
        sessionManager = SessionManager(this)
        biometricAuthManager = BiometricAuthManager(this)
        val database = VulnFollowUpDatabase.getInstance(this)
        val api = NetworkModule.createApi(sessionManager)
        repository = VulnRepository(
            api = api,
            dao = database.vulnerabilityDao(),
            sessionManager = sessionManager
        )
    }
}
