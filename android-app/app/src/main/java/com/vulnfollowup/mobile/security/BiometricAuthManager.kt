package com.vulnfollowup.mobile.security

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.vulnfollowup.mobile.data.local.UserSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Coordinates hardware capability checks, Android Keystore AES-256-GCM vault encryption,
 * and `androidx.biometric.BiometricPrompt` UI flows.
 *
 * Strictly separates Class 3 (`BIOMETRIC_STRONG`) CryptoObject operations from Class 2
 * (`BIOMETRIC_WEAK` / camera Face Unlock) prompts to avoid IllegalArgumentException crashes.
 */
class BiometricAuthManager(context: Context) {

    private val appContext = context.applicationContext
    private val cryptoEngine = AndroidKeyStoreCryptoEngine()
    val vault = BiometricVaultRepository(
        store = DataStoreBiometricPreferencesStore(appContext),
        crypto = cryptoEngine
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val snapshotFlow: Flow<BiometricVaultSnapshot> = vault.snapshotFlow

    fun checkCapability(): BiometricCapability {
        val manager = BiometricManager.from(appContext)
        val strongStatus = manager.canAuthenticate(Authenticators.BIOMETRIC_STRONG)
        if (strongStatus == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricCapability.STRONG_AVAILABLE
        }
        val weakOrStrong = manager.canAuthenticate(
            Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
        )
        return when (weakOrStrong) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.WEAK_AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricCapability.NO_HARDWARE
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun capabilityDescription(capability: BiometricCapability): String = when (capability) {
        BiometricCapability.STRONG_AVAILABLE ->
            "Biometría fuerte (Clase 3 · Hardware Keystore activo)"
        BiometricCapability.WEAK_AVAILABLE ->
            "Biometría facial / estándar disponible (Clase 2)"
        BiometricCapability.NONE_ENROLLED ->
            "No hay huellas ni rostros configurados en este dispositivo"
        BiometricCapability.NO_HARDWARE ->
            "Este dispositivo no dispone de sensor biométrico compatible"
        BiometricCapability.UNAVAILABLE ->
            "El sensor biométrico no está disponible temporalmente"
    }

    fun isHardwareUsable(): Boolean {
        val cap = checkCapability()
        return cap == BiometricCapability.STRONG_AVAILABLE ||
            cap == BiometricCapability.WEAK_AVAILABLE
    }

    suspend fun enrollSessionSilentlyIfEligible(session: UserSession) {
        if (!isHardwareUsable()) return
        val snap = vault.getSnapshot()
        if (snap.userExplicitlyDisabled) return
        try {
            // Silently enroll using Keystore vault key (does not require an extra prompt during password login).
            vault.storeEncryptedSession(
                session = session,
                mode = BiometricVaultMode.KEYSTORE_VAULT,
                cipherOverride = null,
                resetExplicitDisable = false
            )
        } catch (_: Exception) {
            // Non-blocking: user can explicitly enroll later in Ajustes -> Seguridad y biometría.
        }
    }

    fun enrollWithBiometricPrompt(
        activity: FragmentActivity,
        session: UserSession,
        onResult: (Result<Unit>) -> Unit
    ) {
        val capability = checkCapability()
        if (capability != BiometricCapability.STRONG_AVAILABLE &&
            capability != BiometricCapability.WEAK_AVAILABLE
        ) {
            onResult(Result.failure(IllegalStateException(capabilityDescription(capability))))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val useStrongCrypto = capability == BiometricCapability.STRONG_AVAILABLE

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                scope.launch {
                    try {
                        val cipher = if (useStrongCrypto) result.cryptoObject?.cipher else null
                        val mode = if (cipher != null) {
                            BiometricVaultMode.STRONG_CRYPTO
                        } else {
                            BiometricVaultMode.KEYSTORE_VAULT
                        }
                        vault.storeEncryptedSession(
                            session = session,
                            mode = mode,
                            cipherOverride = cipher,
                            resetExplicitDisable = true
                        )
                        activity.runOnUiThread { onResult(Result.success(Unit)) }
                    } catch (e: Exception) {
                        activity.runOnUiThread {
                            onResult(
                                Result.failure(
                                    IllegalStateException(
                                        e.message ?: "Error al guardar la bóveda biométrica en Keystore."
                                    )
                                )
                            )
                        }
                    }
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val msg = if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    "Activación biométrica cancelada por el usuario."
                } else {
                    errString.toString()
                }
                onResult(Result.failure(IllegalStateException(msg)))
            }

            override fun onAuthenticationFailed() {
                // System prompt keeps listening for another retry.
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Activar acceso biométrico")
            .setSubtitle("VulnFollowUp · Seguridad DORA")
            .setDescription("Confirma tu identidad para cifrar tu sesión en Android Keystore.")
            .setNegativeButtonText("Cancelar")

        if (useStrongCrypto) {
            val encryptCipher = try {
                cryptoEngine.createStrongEncryptCipher()
            } catch (_: Exception) {
                null
            }
            if (encryptCipher != null) {
                promptInfoBuilder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
                prompt.authenticate(promptInfoBuilder.build(), BiometricPrompt.CryptoObject(encryptCipher))
                return
            }
        }

        promptInfoBuilder.setAllowedAuthenticators(
            Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
        )
        prompt.authenticate(promptInfoBuilder.build())
    }

    fun authenticateAndUnlockSession(
        activity: FragmentActivity,
        onSuccess: (UserSession) -> Unit,
        onError: (String) -> Unit
    ) {
        scope.launch {
            val capability = checkCapability()
            val snap = vault.getSnapshot()

            activity.runOnUiThread {
                when (capability) {
                    BiometricCapability.NONE_ENROLLED -> {
                        onError("NONE_ENROLLED")
                        return@runOnUiThread
                    }
                    BiometricCapability.NO_HARDWARE -> {
                        onError("Este dispositivo no dispone de sensor biométrico compatible.")
                        return@runOnUiThread
                    }
                    BiometricCapability.UNAVAILABLE -> {
                        onError("El sensor biométrico no está disponible en este momento.")
                        return@runOnUiThread
                    }
                    else -> Unit
                }

                if (!snap.hasEnrolledSession) {
                    onError("Inicia sesión con tu contraseña una vez para vincular tu biometría.")
                    return@runOnUiThread
                }

                launchDecryptPrompt(activity, snap, capability, onSuccess, onError)
            }
        }
    }

    fun verifyIdentityOnly(
        activity: FragmentActivity,
        title: String = "Verificar identidad",
        subtitle: String = "VulnFollowUp · Sesión protegida",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val capability = checkCapability()
        if (capability != BiometricCapability.STRONG_AVAILABLE &&
            capability != BiometricCapability.WEAK_AVAILABLE
        ) {
            onError(capabilityDescription(capability))
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val msg = if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        "Verificación cancelada."
                    } else {
                        errString.toString()
                    }
                    onError(msg)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription("Confirma tu huella o rostro para continuar.")
            .setNegativeButtonText("Cancelar")
            .setAllowedAuthenticators(
                Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(info)
    }

    private fun launchDecryptPrompt(
        activity: FragmentActivity,
        snap: BiometricVaultSnapshot,
        capability: BiometricCapability,
        onSuccess: (UserSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val useStrongCrypto = snap.vaultMode == BiometricVaultMode.STRONG_CRYPTO &&
            capability == BiometricCapability.STRONG_AVAILABLE

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                scope.launch {
                    val cipher = if (useStrongCrypto) result.cryptoObject?.cipher else null
                    val decrypted = vault.decryptStoredSession(cipherOverride = cipher)
                    activity.runOnUiThread {
                        decrypted.fold(
                            onSuccess = onSuccess,
                            onFailure = { err -> onError(err.message ?: "No se pudo desbloquear la sesión.") }
                        )
                    }
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    // User intentionally chose password fallback; stay silently on login.
                    return
                }
                onError(errString.toString())
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Acceso biométrico")
            .setSubtitle("VulnFollowUp · Seguridad DORA")
            .setDescription("Verifica tu huella o rostro para descifrar tu sesión segura.")
            .setNegativeButtonText("Usar contraseña")

        if (useStrongCrypto) {
            val decryptCipher = try {
                cryptoEngine.createStrongDecryptCipher(snap.ivB64!!)
            } catch (_: KeyPermanentlyInvalidatedException) {
                scope.launch { vault.handleKeyInvalidated() }
                onError("Los datos biométricos del dispositivo cambiaron. Inicia sesión con contraseña.")
                return
            } catch (_: Exception) {
                null
            }
            if (decryptCipher != null) {
                infoBuilder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
                prompt.authenticate(infoBuilder.build(), BiometricPrompt.CryptoObject(decryptCipher))
                return
            }
        }

        infoBuilder.setAllowedAuthenticators(
            Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
        )
        prompt.authenticate(infoBuilder.build())
    }

    fun buildEnrollSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }
}
