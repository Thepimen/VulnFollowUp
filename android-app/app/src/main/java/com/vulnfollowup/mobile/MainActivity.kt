package com.vulnfollowup.mobile

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.security.BiometricVaultSnapshot
import com.vulnfollowup.mobile.ui.components.BiometricScanIcon
import com.vulnfollowup.mobile.ui.components.VulnFollowUpLogo
import com.vulnfollowup.mobile.ui.navigation.VulnNavGraph
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder
import com.vulnfollowup.mobile.ui.theme.VulnFollowUpTheme
import kotlinx.coroutines.launch

/**
 * FragmentActivity host required for `androidx.biometric.BiometricPrompt`,
 * compatible with `android:Theme.Material.NoActionBar`.
 */
class MainActivity : FragmentActivity() {

    private var wasStopped = false
    private val resumeLockRequested = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(FigmaBackground.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(FigmaBackground.toArgb())
        )
        val app = application as VulnFollowUpApp

        setContent {
            val session by app.sessionManager.sessionState.collectAsStateWithLifecycle()
            val vaultState by app.biometricAuthManager.snapshotFlow.collectAsStateWithLifecycle(
                initialValue = BiometricVaultSnapshot()
            )
            var isLocked by remember { mutableStateOf(false) }
            var lockError by remember { mutableStateOf<String?>(null) }
            val scope = rememberCoroutineScope()

            val triggerUnlock = {
                lockError = null
                app.biometricAuthManager.verifyIdentityOnly(
                    activity = this@MainActivity,
                    title = "Desbloquear VulnFollowUp",
                    subtitle = "Sesión protegida · DORA",
                    onSuccess = {
                        isLocked = false
                        lockError = null
                    },
                    onError = { err -> lockError = err }
                )
            }

            LaunchedEffect(resumeLockRequested.value, session, vaultState.lockOnResume) {
                if (resumeLockRequested.value) {
                    resumeLockRequested.value = false
                    if (session != null &&
                        vaultState.lockOnResume &&
                        vaultState.biometricEnabled &&
                        app.biometricAuthManager.isHardwareUsable()
                    ) {
                        isLocked = true
                        triggerUnlock()
                    }
                }
            }

            VulnFollowUpTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    VulnNavGraph(
                        sessionManager = app.sessionManager,
                        repository = app.repository,
                        biometricAuthManager = app.biometricAuthManager,
                        hostActivity = this@MainActivity
                    )

                    if (isLocked && session != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(FigmaBackground.copy(alpha = 0.98f))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = FigmaCardSurface,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, FigmaSubtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    VulnFollowUpLogo(compact = true)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = Color(0xFF282A2F),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, FigmaSubtleBorder),
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            BiometricScanIcon(
                                                tint = FigmaInkPrimary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Sesión bloqueada",
                                        color = FigmaInkPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Verifica tu huella o rostro para volver al panel de ${session?.displayFullName}.",
                                        color = FigmaInkMuted,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!lockError.isNullOrBlank()) {
                                        Text(
                                            text = lockError ?: "",
                                            color = Color(0xFFE83864),
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Button(
                                        onClick = triggerUnlock,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF0B0C0F)
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Text("Desbloquear con biometría", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                app.sessionManager.clearSession()
                                                isLocked = false
                                                lockError = null
                                            }
                                        }
                                    ) {
                                        Text("Cerrar sesión y usar contraseña", color = FigmaInkMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        wasStopped = true
    }

    override fun onStart() {
        super.onStart()
        if (wasStopped) {
            wasStopped = false
            resumeLockRequested.value = true
        }
    }
}
