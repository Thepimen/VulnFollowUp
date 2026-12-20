package com.vulnfollowup.mobile

import com.vulnfollowup.mobile.data.local.SessionStorage
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.local.VulnerabilityDao
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.remote.AiChatRequestDto
import com.vulnfollowup.mobile.data.remote.AiChatResponseDto
import com.vulnfollowup.mobile.data.remote.LoginRequestDto
import com.vulnfollowup.mobile.data.remote.LoginResponseDto
import com.vulnfollowup.mobile.data.remote.PaginatedResponseDto
import com.vulnfollowup.mobile.data.remote.StatusTransitionRequestDto
import com.vulnfollowup.mobile.data.remote.VulnFollowUpApi
import com.vulnfollowup.mobile.data.remote.VulnerabilityDetailDto
import com.vulnfollowup.mobile.data.remote.VulnerabilitySummaryDto
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.data.repository.normalizeLoginIdentifier
import com.vulnfollowup.mobile.security.BiometricCryptoEngine
import com.vulnfollowup.mobile.security.BiometricPreferencesStore
import com.vulnfollowup.mobile.security.BiometricVaultMode
import com.vulnfollowup.mobile.security.BiometricVaultRepository
import com.vulnfollowup.mobile.security.BiometricVaultSnapshot
import com.vulnfollowup.mobile.security.EncryptedBlob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.util.Base64
import javax.crypto.Cipher

class BiometricAndFigmaFlowsTest {

    private class InMemoryBiometricStore : BiometricPreferencesStore {
        private val flow = MutableStateFlow(BiometricVaultSnapshot())
        override val snapshotFlow: Flow<BiometricVaultSnapshot> = flow
        override suspend fun readSnapshot(): BiometricVaultSnapshot = flow.value
        override suspend fun updateSnapshot(transform: (BiometricVaultSnapshot) -> BiometricVaultSnapshot) {
            flow.value = transform(flow.value)
        }
        override suspend fun clearVaultPayload(explicitlyDisabled: Boolean) {
            updateSnapshot { current ->
                current.copy(
                    biometricEnabled = false,
                    userExplicitlyDisabled = explicitlyDisabled,
                    lockOnResume = if (explicitlyDisabled) false else current.lockOnResume,
                    encryptedPayloadB64 = null,
                    ivB64 = null,
                    vaultMode = BiometricVaultMode.KEYSTORE_VAULT,
                    enrolledLabel = null
                )
            }
        }
    }

    private class XorTestCryptoEngine : BiometricCryptoEngine {
        var strongKeyDeleted = false
        private fun xor(bytes: ByteArray): ByteArray = ByteArray(bytes.size) { i -> (bytes[i].toInt() xor 0x5A).toByte() }

        override fun encrypt(plaintext: ByteArray, mode: BiometricVaultMode): EncryptedBlob =
            EncryptedBlob(
                ciphertextB64 = Base64.getEncoder().encodeToString(xor(plaintext)),
                ivB64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3, 4))
            )

        override fun decrypt(blob: EncryptedBlob, mode: BiometricVaultMode): ByteArray =
            xor(Base64.getDecoder().decode(blob.ciphertextB64))

        override fun createStrongEncryptCipher(): Cipher? = null
        override fun createStrongDecryptCipher(ivB64: String): Cipher? = null
        override fun encryptWithCipher(cipher: Cipher, plaintext: ByteArray): EncryptedBlob =
            encrypt(plaintext, BiometricVaultMode.STRONG_CRYPTO)
        override fun decryptWithCipher(cipher: Cipher, ciphertextB64: String): ByteArray =
            xor(Base64.getDecoder().decode(ciphertextB64))
        override fun deleteStrongKey() {
            strongKeyDeleted = true
        }
    }

    private class InMemorySessionStorage : SessionStorage {
        var current: UserSession? = null
        override fun currentAccessToken(): String? = current?.accessToken
        override suspend fun saveSession(session: UserSession) { current = session }
        override suspend fun clearSession() { current = null }
    }

    private class InMemoryDao : VulnerabilityDao {
        private val map = linkedMapOf<Int, VulnerabilityEntity>()
        override suspend fun queryCached(severity: String?, status: String?, search: String?): List<VulnerabilityEntity> =
            map.values.toList()
        override suspend fun getById(id: Int): VulnerabilityEntity? = map[id]
        override suspend fun upsertAll(items: List<VulnerabilityEntity>) { items.forEach { map[it.id] = it } }
        override suspend fun upsertOne(item: VulnerabilityEntity) { map[item.id] = item }
        override suspend fun updateLocalStatus(id: Int, newStatus: String, syncedAt: Long) {
            map[id]?.let { map[id] = it.copy(status = newStatus, lastSyncedAt = syncedAt) }
        }
    }

    private class LoginBehaviorApi(
        val onLogin: suspend (LoginRequestDto) -> LoginResponseDto
    ) : VulnFollowUpApi {
        var lastUsername: String? = null
        override suspend fun login(request: LoginRequestDto): LoginResponseDto {
            lastUsername = request.username
            return onLogin(request)
        }
        override suspend fun getVulnerabilities(
            severity: String?,
            status: String?,
            search: String?,
            page: Int,
            size: Int,
            sort: String
        ): PaginatedResponseDto<VulnerabilitySummaryDto> = throw IOException("offline")
        override suspend fun getVulnerabilityById(id: Int): VulnerabilityDetailDto = throw IOException("offline")
        override suspend fun updateVulnerabilityStatus(
            id: Int,
            request: StatusTransitionRequestDto
        ): VulnerabilityDetailDto = throw IOException("offline")
    }

    @Test
    fun biometricVaultEncryptsRoundTripAndSurvivesActiveSessionLogout() = runBlocking {
        val sessionStore = InMemorySessionStorage()
        val bioStore = InMemoryBiometricStore()
        val crypto = XorTestCryptoEngine()
        val vault = BiometricVaultRepository(bioStore, crypto)

        val original = UserSession(
            accessToken = "jwt-secret-123",
            userId = 1,
            username = "admin_dora",
            fullName = "Alejandro Martín",
            role = "ADMIN",
            email = "alejandro@empresa.com",
            isOfflineDemo = false
        )

        vault.storeEncryptedSession(original, BiometricVaultMode.KEYSTORE_VAULT)
        sessionStore.saveSession(original)
        // Simulate "Cerrar sesión"
        sessionStore.clearSession()

        assertNull(sessionStore.current)
        assertTrue(vault.getSnapshot().hasEnrolledSession)

        val restored = vault.decryptStoredSession().getOrThrow()
        assertEquals("jwt-secret-123", restored.accessToken)
        assertEquals("ADMIN", restored.role)
        assertEquals("Alejandro Martín", restored.displayFullName)
    }

    @Test
    fun disablingBiometricsWipesVaultAndDeletesStrongKey() = runBlocking {
        val bioStore = InMemoryBiometricStore()
        val crypto = XorTestCryptoEngine()
        val vault = BiometricVaultRepository(bioStore, crypto)

        vault.storeEncryptedSession(
            UserSession("tok", 2, "analyst_soc", "Elena Silva", "ANALYST", "elena.silva@empresa.com")
        )
        vault.setLockOnResume(true)
        assertTrue(vault.getSnapshot().hasEnrolledSession)

        vault.disableBiometrics()

        val snap = vault.getSnapshot()
        assertFalse(snap.hasEnrolledSession)
        assertFalse(snap.biometricEnabled)
        assertFalse(snap.lockOnResume)
        assertTrue(snap.userExplicitlyDisabled)
        assertTrue(crypto.strongKeyDeleted)
    }

    @Test
    fun figmaEmailsNormalizeToBackendUsernames() {
        assertEquals("admin_dora", normalizeLoginIdentifier("alejandro@empresa.com"))
        assertEquals("analyst_soc", normalizeLoginIdentifier("elena.silva@empresa.com"))
        assertEquals("auditor_viewer", normalizeLoginIdentifier("carlos.mendez@cliente-fin.com"))
        assertEquals("custom_user", normalizeLoginIdentifier("  custom_user  "))
    }

    @Test
    fun offlineDemoLoginActivatesOnIOExceptionAndSeedsRoom() = runBlocking {
        val dao = InMemoryDao()
        val sessionStore = InMemorySessionStorage()
        val api = LoginBehaviorApi { throw IOException("Connection refused") }
        val repo = VulnRepository(api, dao, sessionStore)

        val session = repo.login("alejandro@empresa.com", "AdminDora#2026!").getOrThrow()

        assertTrue(session.isOfflineDemo)
        assertEquals("ADMIN", session.role)
        assertEquals("Alejandro Martín", session.displayFullName)
        assertEquals("admin_dora", api.lastUsername)
        assertTrue(dao.queryCached(null, null, null).isNotEmpty())
    }

    @Test
    fun offlineDemoLoginNeverMasksHttp401FromLiveBackend() = runBlocking {
        val dao = InMemoryDao()
        val sessionStore = InMemorySessionStorage()
        val api = LoginBehaviorApi {
            throw HttpException(
                Response.error<LoginResponseDto>(
                    401,
                    """{"code":"UNAUTHORIZED","message":"Credenciales inválidas"}"""
                        .toResponseBody("application/json".toMediaType())
                )
            )
        }
        val repo = VulnRepository(api, dao, sessionStore)

        val result = repo.login("alejandro@empresa.com", "AdminDora#2026!")

        assertTrue(result.isFailure)
        assertNull(sessionStore.current)
    }

    @Test
    fun roleDisplayHelpersMatchAllThreeFigmaSettingsVariants() {
        val admin = UserSession("t", 1, "admin_dora", "Admin", "ADMIN")
        val analyst = UserSession("t", 2, "analyst_soc", "Analyst", "ANALYST")
        val viewer = UserSession("t", 4, "auditor_viewer", "Viewer", "VIEWER")

        assertEquals("Alejandro Martín", admin.displayFullName)
        assertEquals("Alejandro", admin.firstName)
        assertEquals("Rol: Administrador", admin.settingsRoleLabel)
        assertEquals("Admin", admin.shortRoleBadge)

        assertEquals("Elena Silva", analyst.displayFullName)
        assertEquals("Rol: Analista", analyst.settingsRoleLabel)
        assertEquals("Analista", analyst.shortRoleBadge)

        assertEquals("Carlos Méndez", viewer.displayFullName)
        assertEquals("Rol: Lector", viewer.settingsRoleLabel)
        assertEquals("Lector", viewer.shortRoleBadge)
    }

    @Test
    fun askAiAssistantReturnsBedrockResponseAndHandlesOfflineFailure() = runBlocking {
        val onlineApi = object : VulnFollowUpApi {
            override suspend fun login(request: LoginRequestDto): LoginResponseDto = throw IOException("unused")
            override suspend fun getVulnerabilities(
                severity: String?,
                status: String?,
                search: String?,
                page: Int,
                size: Int,
                sort: String
            ): PaginatedResponseDto<VulnerabilitySummaryDto> = throw IOException("unused")
            override suspend fun getVulnerabilityById(id: Int): VulnerabilityDetailDto = throw IOException("unused")
            override suspend fun updateVulnerabilityStatus(
                id: Int,
                request: StatusTransitionRequestDto
            ): VulnerabilityDetailDto = throw IOException("unused")
            override suspend fun chatWithAssistant(request: AiChatRequestDto): AiChatResponseDto =
                AiChatResponseDto(
                    reply = "Mitiga VFU-0012 aplicando parche TLS.",
                    provider = "AMAZON_BEDROCK",
                    modelId = "eu.amazon.nova-lite-v1:0",
                    region = "eu-west-1"
                )
        }
        val onlineRepo = VulnRepository(onlineApi, InMemoryDao(), InMemorySessionStorage())
        val onlineRes = onlineRepo.askAiAssistant("Plan de mitigación").getOrThrow()
        assertEquals("AMAZON_BEDROCK", onlineRes.provider)
        assertEquals("eu.amazon.nova-lite-v1:0", onlineRes.modelId)

        val offlineApi = LoginBehaviorApi { throw IOException("offline") }
        val offlineRepo = VulnRepository(offlineApi, InMemoryDao(), InMemorySessionStorage())
        val offlineRes = offlineRepo.askAiAssistant("Plan de mitigación")
        assertTrue(offlineRes.isFailure)
    }
}
