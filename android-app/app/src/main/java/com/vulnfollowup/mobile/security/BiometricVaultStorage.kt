package com.vulnfollowup.mobile.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.vulnfollowup.mobile.data.local.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.biometricVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vulnfollowup_biometric_vault"
)

enum class BiometricCapability {
    STRONG_AVAILABLE,
    WEAK_AVAILABLE,
    NONE_ENROLLED,
    NO_HARDWARE,
    UNAVAILABLE
}

enum class BiometricVaultMode {
    KEYSTORE_VAULT,
    STRONG_CRYPTO
}

data class BiometricVaultSnapshot(
    val biometricEnabled: Boolean = false,
    val userExplicitlyDisabled: Boolean = false,
    val lockOnResume: Boolean = false,
    val encryptedPayloadB64: String? = null,
    val ivB64: String? = null,
    val vaultMode: BiometricVaultMode = BiometricVaultMode.KEYSTORE_VAULT,
    val enrolledLabel: String? = null,
    val notifyCritical: Boolean = true,
    val notifyStatus: Boolean = true
) {
    val hasEnrolledSession: Boolean
        get() = biometricEnabled &&
            !encryptedPayloadB64.isNullOrBlank() &&
            !ivB64.isNullOrBlank()
}

data class EncryptedBlob(
    val ciphertextB64: String,
    val ivB64: String
)

interface BiometricCryptoEngine {
    fun encrypt(plaintext: ByteArray, mode: BiometricVaultMode): EncryptedBlob
    fun decrypt(blob: EncryptedBlob, mode: BiometricVaultMode): ByteArray
    fun createStrongEncryptCipher(): Cipher?
    fun createStrongDecryptCipher(ivB64: String): Cipher?
    fun encryptWithCipher(cipher: Cipher, plaintext: ByteArray): EncryptedBlob
    fun decryptWithCipher(cipher: Cipher, ciphertextB64: String): ByteArray
    fun deleteStrongKey()
}

interface BiometricPreferencesStore {
    val snapshotFlow: Flow<BiometricVaultSnapshot>
    suspend fun readSnapshot(): BiometricVaultSnapshot
    suspend fun updateSnapshot(transform: (BiometricVaultSnapshot) -> BiometricVaultSnapshot)
    suspend fun clearVaultPayload(explicitlyDisabled: Boolean)
}

class DataStoreBiometricPreferencesStore(context: Context) : BiometricPreferencesStore {

    private val dataStore = context.applicationContext.biometricVaultDataStore

    override val snapshotFlow: Flow<BiometricVaultSnapshot> = dataStore.data.map { prefs ->
        val modeName = prefs[KEY_VAULT_MODE] ?: BiometricVaultMode.KEYSTORE_VAULT.name
        val mode = try {
            BiometricVaultMode.valueOf(modeName)
        } catch (_: IllegalArgumentException) {
            BiometricVaultMode.KEYSTORE_VAULT
        }
        BiometricVaultSnapshot(
            biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            userExplicitlyDisabled = prefs[KEY_USER_DISABLED] ?: false,
            lockOnResume = prefs[KEY_LOCK_ON_RESUME] ?: false,
            encryptedPayloadB64 = prefs[KEY_ENCRYPTED_PAYLOAD],
            ivB64 = prefs[KEY_IV],
            vaultMode = mode,
            enrolledLabel = prefs[KEY_ENROLLED_LABEL],
            notifyCritical = prefs[KEY_NOTIFY_CRITICAL] ?: true,
            notifyStatus = prefs[KEY_NOTIFY_STATUS] ?: true
        )
    }

    override suspend fun readSnapshot(): BiometricVaultSnapshot = snapshotFlow.first()

    override suspend fun updateSnapshot(
        transform: (BiometricVaultSnapshot) -> BiometricVaultSnapshot
    ) {
        dataStore.edit { prefs ->
            val currentMode = prefs[KEY_VAULT_MODE] ?: BiometricVaultMode.KEYSTORE_VAULT.name
            val current = BiometricVaultSnapshot(
                biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
                userExplicitlyDisabled = prefs[KEY_USER_DISABLED] ?: false,
                lockOnResume = prefs[KEY_LOCK_ON_RESUME] ?: false,
                encryptedPayloadB64 = prefs[KEY_ENCRYPTED_PAYLOAD],
                ivB64 = prefs[KEY_IV],
                vaultMode = try {
                    BiometricVaultMode.valueOf(currentMode)
                } catch (_: IllegalArgumentException) {
                    BiometricVaultMode.KEYSTORE_VAULT
                },
                enrolledLabel = prefs[KEY_ENROLLED_LABEL],
                notifyCritical = prefs[KEY_NOTIFY_CRITICAL] ?: true,
                notifyStatus = prefs[KEY_NOTIFY_STATUS] ?: true
            )
            val next = transform(current)
            prefs[KEY_BIOMETRIC_ENABLED] = next.biometricEnabled
            prefs[KEY_USER_DISABLED] = next.userExplicitlyDisabled
            prefs[KEY_LOCK_ON_RESUME] = next.lockOnResume
            if (next.encryptedPayloadB64 != null) {
                prefs[KEY_ENCRYPTED_PAYLOAD] = next.encryptedPayloadB64
            } else {
                prefs.remove(KEY_ENCRYPTED_PAYLOAD)
            }
            if (next.ivB64 != null) {
                prefs[KEY_IV] = next.ivB64
            } else {
                prefs.remove(KEY_IV)
            }
            prefs[KEY_VAULT_MODE] = next.vaultMode.name
            if (next.enrolledLabel != null) {
                prefs[KEY_ENROLLED_LABEL] = next.enrolledLabel
            } else {
                prefs.remove(KEY_ENROLLED_LABEL)
            }
            prefs[KEY_NOTIFY_CRITICAL] = next.notifyCritical
            prefs[KEY_NOTIFY_STATUS] = next.notifyStatus
        }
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

    companion object {
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_USER_DISABLED = booleanPreferencesKey("user_explicitly_disabled")
        private val KEY_LOCK_ON_RESUME = booleanPreferencesKey("lock_on_resume")
        private val KEY_ENCRYPTED_PAYLOAD = stringPreferencesKey("encrypted_payload_b64")
        private val KEY_IV = stringPreferencesKey("iv_b64")
        private val KEY_VAULT_MODE = stringPreferencesKey("vault_mode")
        private val KEY_ENROLLED_LABEL = stringPreferencesKey("enrolled_label")
        private val KEY_NOTIFY_CRITICAL = booleanPreferencesKey("notify_critical")
        private val KEY_NOTIFY_STATUS = booleanPreferencesKey("notify_status")
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM engine supporting:
 * 1) `vulnfollowup_keystore_vault_v1`: Keystore-protected key for automatic silent enrollment
 *    and Class 2 (Weak) Face Unlock biometric gating.
 * 2) `vulnfollowup_biometric_strong_v1`: Biometric-bound key (`setUserAuthenticationRequired(true)`,
 *    `setInvalidatedByBiometricEnrollment(true)`) strictly for Class 3 `BIOMETRIC_STRONG` CryptoObject.
 */
class AndroidKeyStoreCryptoEngine : BiometricCryptoEngine {

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun getOrCreateKey(alias: String, requireUserAuth: Boolean): SecretKey {
        val ks = keyStore()
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val specBuilder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (requireUserAuth) {
            specBuilder.setUserAuthenticationRequired(true)
            specBuilder.setInvalidatedByBiometricEnrollment(true)
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(specBuilder.build())
        return generator.generateKey()
    }

    override fun encrypt(plaintext: ByteArray, mode: BiometricVaultMode): EncryptedBlob {
        val alias = if (mode == BiometricVaultMode.STRONG_CRYPTO) STRONG_KEY_ALIAS else VAULT_KEY_ALIAS
        val key = getOrCreateKey(alias, requireUserAuth = mode == BiometricVaultMode.STRONG_CRYPTO)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return encryptWithCipher(cipher, plaintext)
    }

    override fun decrypt(blob: EncryptedBlob, mode: BiometricVaultMode): ByteArray {
        val alias = if (mode == BiometricVaultMode.STRONG_CRYPTO) STRONG_KEY_ALIAS else VAULT_KEY_ALIAS
        val key = keyStore().getKey(alias, null) as? SecretKey
            ?: throw IllegalStateException("No existe clave en Android Keystore para desbloquear la sesión.")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val ivBytes = Base64.getDecoder().decode(blob.ivB64)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, ivBytes))
        return decryptWithCipher(cipher, blob.ciphertextB64)
    }

    override fun createStrongEncryptCipher(): Cipher? {
        return try {
            val key = getOrCreateKey(STRONG_KEY_ALIAS, requireUserAuth = true)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteStrongKey()
            val key = getOrCreateKey(STRONG_KEY_ALIAS, requireUserAuth = true)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
            }
        }
    }

    override fun createStrongDecryptCipher(ivB64: String): Cipher? {
        val key = keyStore().getKey(STRONG_KEY_ALIAS, null) as? SecretKey ?: return null
        val ivBytes = Base64.getDecoder().decode(ivB64)
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, ivBytes))
        }
    }

    override fun encryptWithCipher(cipher: Cipher, plaintext: ByteArray): EncryptedBlob {
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(
            ciphertextB64 = Base64.getEncoder().encodeToString(ciphertext),
            ivB64 = Base64.getEncoder().encodeToString(cipher.iv)
        )
    }

    override fun decryptWithCipher(cipher: Cipher, ciphertextB64: String): ByteArray {
        val ciphertext = Base64.getDecoder().decode(ciphertextB64)
        return cipher.doFinal(ciphertext)
    }

    override fun deleteStrongKey() {
        try {
            val ks = keyStore()
            if (ks.containsAlias(STRONG_KEY_ALIAS)) {
                ks.deleteEntry(STRONG_KEY_ALIAS)
            }
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        const val VAULT_KEY_ALIAS = "vulnfollowup_keystore_vault_v1"
        const val STRONG_KEY_ALIAS = "vulnfollowup_biometric_strong_v1"
    }
}

/**
 * Pure Kotlin coordinator over [BiometricPreferencesStore] and [BiometricCryptoEngine],
 * keeping session serialization and Keystore vault transitions unit-testable on the JVM.
 */
class BiometricVaultRepository(
    private val store: BiometricPreferencesStore,
    private val crypto: BiometricCryptoEngine,
    private val gson: Gson = Gson()
) {
    val snapshotFlow: Flow<BiometricVaultSnapshot> = store.snapshotFlow

    suspend fun getSnapshot(): BiometricVaultSnapshot = store.readSnapshot()

    suspend fun storeEncryptedSession(
        session: UserSession,
        mode: BiometricVaultMode = BiometricVaultMode.KEYSTORE_VAULT,
        cipherOverride: Cipher? = null,
        resetExplicitDisable: Boolean = false
    ) {
        val payloadBytes = gson.toJson(session).toByteArray(Charsets.UTF_8)
        val blob = if (cipherOverride != null) {
            crypto.encryptWithCipher(cipherOverride, payloadBytes)
        } else {
            crypto.encrypt(payloadBytes, mode)
        }
        val label = "${session.displayFullName} · ${session.shortRoleBadge}"
        store.updateSnapshot { current ->
            current.copy(
                biometricEnabled = true,
                userExplicitlyDisabled = if (resetExplicitDisable) false else current.userExplicitlyDisabled,
                encryptedPayloadB64 = blob.ciphertextB64,
                ivB64 = blob.ivB64,
                vaultMode = mode,
                enrolledLabel = label
            )
        }
    }

    suspend fun decryptStoredSession(cipherOverride: Cipher? = null): Result<UserSession> {
        val snap = store.readSnapshot()
        if (!snap.hasEnrolledSession) {
            return Result.failure(
                IllegalStateException("Inicia sesión con tu contraseña una vez para vincular tu biometría.")
            )
        }
        return try {
            val payloadBytes = if (cipherOverride != null) {
                crypto.decryptWithCipher(cipherOverride, snap.encryptedPayloadB64!!)
            } else {
                crypto.decrypt(
                    blob = EncryptedBlob(snap.encryptedPayloadB64!!, snap.ivB64!!),
                    mode = snap.vaultMode
                )
            }
            val json = payloadBytes.toString(Charsets.UTF_8)
            val session = gson.fromJson(json, UserSession::class.java)
                ?: throw IllegalStateException("La sesión biométrica cifrada está dañada.")
            Result.success(session)
        } catch (_: KeyPermanentlyInvalidatedException) {
            crypto.deleteStrongKey()
            store.clearVaultPayload(explicitlyDisabled = false)
            Result.failure(
                IllegalStateException(
                    "Los datos biométricos del dispositivo cambiaron. Vuelve a iniciar sesión con contraseña."
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.message ?: "No se pudo descifrar la sesión biométrica. Inicia sesión con contraseña."
                )
            )
        }
    }

    suspend fun disableBiometrics() {
        crypto.deleteStrongKey()
        store.clearVaultPayload(explicitlyDisabled = true)
    }

    suspend fun handleKeyInvalidated() {
        crypto.deleteStrongKey()
        store.clearVaultPayload(explicitlyDisabled = false)
    }

    suspend fun setLockOnResume(enabled: Boolean) {
        store.updateSnapshot { it.copy(lockOnResume = enabled) }
    }

    suspend fun setNotifyCritical(enabled: Boolean) {
        store.updateSnapshot { it.copy(notifyCritical = enabled) }
    }

    suspend fun setNotifyStatus(enabled: Boolean) {
        store.updateSnapshot { it.copy(notifyStatus = enabled) }
    }
}
