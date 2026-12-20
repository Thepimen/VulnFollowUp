package com.vulnfollowup.mobile.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.security.BiometricAuthManager
import com.vulnfollowup.mobile.security.BiometricCapability
import com.vulnfollowup.mobile.ui.components.ProfileAvatar
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalAccent
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalBg
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLogoutBg
import com.vulnfollowup.mobile.ui.theme.FigmaLogoutBorder
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaLowBg
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

/**
 * Screens 05, 08, 09 · Ajustes — Renders the exact RBAC Figma variant:
 * - ADMIN (`05-ajustes-admin.png`)
 * - ANALYST (`08-ajustes-analista.png`)
 * - VIEWER (`09-ajustes-lector.png`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    session: UserSession?,
    viewModel: SettingsViewModel,
    biometricAuthManager: BiometricAuthManager,
    hostActivity: FragmentActivity?,
    onOpenReports: () -> Unit,
    onLoggedOut: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val role = session?.role?.uppercase() ?: "VIEWER"

    val rolePillBg = when (role) {
        "ADMIN" -> Color(0xFF393A3D)
        "ANALYST" -> FigmaLowBg
        else -> Color(0xFF28292F)
    }
    val rolePillBorder = when (role) {
        "ADMIN" -> null
        "ANALYST" -> BorderStroke(1.dp, FigmaLowAccent.copy(alpha = 0.45f))
        else -> BorderStroke(1.dp, Color(0xFF454750))
    }
    val rolePillInk = when (role) {
        "ADMIN" -> FigmaPrimaryWhite
        "ANALYST" -> FigmaLowAccent
        else -> FigmaInkSecondary
    }

    val sectionLabel = when (role) {
        "ADMIN" -> "ADMINISTRACIÓN"
        "ANALYST" -> "OPERACIÓN Y ANÁLISIS"
        else -> "ACCESO DE CLIENTE"
    }
    val sectionIcon = when (role) {
        "ADMIN" -> Icons.Outlined.PeopleOutline
        "ANALYST" -> Icons.Outlined.VerifiedUser
        else -> Icons.Outlined.RemoveRedEye
    }
    val sectionIconTint = when (role) {
        "ANALYST" -> FigmaLowAccent
        else -> FigmaInkSecondary
    }
    val sectionTitle = when (role) {
        "ADMIN" -> "Gestión de roles y permisos"
        "ANALYST" -> "Activos, CVSS y remediación"
        else -> "Consulta de evidencias (DORA)"
    }
    val sectionSubtitle = when (role) {
        "ADMIN" -> "Define el acceso de tu equipo"
        "ANALYST" -> "Gestión técnica y consulta de proveedores TIC"
        else -> "Solo lectura de informes y proveedores TIC"
    }
    val notifTitle = when (role) {
        "ADMIN" -> "Notificaciones de alertas críticas"
        "ANALYST" -> "Notificaciones de remediación"
        else -> "Avisos de riesgos resueltos"
    }
    val notifSubtitle = when (role) {
        "ADMIN" -> "Recibe avisos en tiempo real"
        "ANALYST" -> "Alertas críticas y cambios de estado"
        else -> "Recibe alertas al cerrarse una incidencia"
    }
    val bioTitle = when (role) {
        "ANALYST" -> "Caché offline y biometría"
        else -> "Seguridad y biometría"
    }
    val bioSubtitle = when (role) {
        "ADMIN" -> "Contraseña y biometría"
        "ANALYST" -> "Consulta sin conexión y biometría"
        else -> "Contraseña, caché local y biometría"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FigmaBackground)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 26.dp
            )
    ) {
        Text(
            text = "Ajustes",
            color = FigmaPrimaryWhite,
            fontSize = 31.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Profile Card
        Surface(
            color = FigmaCardSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ProfileAvatar(role = role, size = 66.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session?.displayFullName ?: "Carlos Méndez",
                            color = FigmaPrimaryWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = session?.displayEmail ?: "usuario@empresa.com",
                            color = FigmaInkMuted,
                            fontSize = 13.sp
                        )
                    }
                }

                Surface(
                    color = rolePillBg,
                    shape = RoundedCornerShape(10.dp),
                    border = rolePillBorder
                ) {
                    Text(
                        text = session?.settingsRoleLabel ?: "Rol: Lector",
                        color = rolePillInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Role-specific Section
        Text(
            text = sectionLabel,
            color = FigmaInkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )

        Surface(
            color = FigmaCardSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            SettingsRowItem(
                icon = sectionIcon,
                iconTint = sectionIconTint,
                title = sectionTitle,
                subtitle = sectionSubtitle,
                showChevron = role != "VIEWER",
                onClick = {
                    if (role == "ANALYST") {
                        onOpenReports()
                    } else {
                        viewModel.setRoleInfoSheetVisible(true)
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Preferences Section
        Text(
            text = "PREFERENCIAS",
            color = FigmaInkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )

        Surface(
            color = FigmaCardSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.Outlined.Notifications,
                    iconTint = FigmaInkSecondary,
                    title = notifTitle,
                    subtitle = notifSubtitle,
                    showChevron = true,
                    onClick = { viewModel.setNotificationsSheetVisible(true) }
                )
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.07f),
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                SettingsRowItem(
                    icon = Icons.Outlined.Lock,
                    iconTint = FigmaInkSecondary,
                    title = bioTitle,
                    subtitle = bioSubtitle,
                    showChevron = true,
                    onClick = { viewModel.setSecuritySheetVisible(true) }
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Burgundy Logout Button matching 05 / 08 / 09
        Surface(
            onClick = { viewModel.logout(onLoggedOut) },
            color = FigmaLogoutBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, FigmaLogoutBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    tint = FigmaCriticalAccent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cerrar sesión",
                    color = FigmaCriticalAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "VulnFollowUp · Versión 1.0.0",
            color = FigmaInkMuted,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    // Security & Biometrics Modal Bottom Sheet
    if (state.showSecuritySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val hardwareUsable = state.capability == BiometricCapability.STRONG_AVAILABLE ||
            state.capability == BiometricCapability.WEAK_AVAILABLE

        ModalBottomSheet(
            onDismissRequest = { viewModel.setSecuritySheetVisible(false) },
            sheetState = sheetState,
            containerColor = FigmaCardSurface,
            contentColor = FigmaInkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        tint = FigmaLowAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Seguridad y biometría",
                        color = FigmaPrimaryWhite,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Hardware Status Card
                Surface(
                    color = Color(0xFF25272D),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FigmaSubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Estado del sensor biométrico",
                            color = FigmaInkMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = biometricAuthManager.capabilityDescription(state.capability),
                            color = if (hardwareUsable) FigmaLowAccent else FigmaInkSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (state.vault.hasEnrolledSession) {
                            Text(
                                text = "Sesión cifrada en Keystore: ${state.vault.enrolledLabel ?: session?.displayFullName}",
                                color = FigmaInkMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (!state.feedbackMessage.isNullOrBlank()) {
                    Surface(
                        color = FigmaLowBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.feedbackMessage ?: "",
                            color = FigmaLowAccent,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = FigmaCriticalBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage ?: "",
                            color = Color(0xFFFFD6E0),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Toggle 1: Enable/Disable Biometric Unlock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Acceso con huella o Face ID",
                            color = FigmaPrimaryWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Cifra tu sesión JWT con AES-256-GCM en Android Keystore",
                            color = FigmaInkMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    Switch(
                        checked = state.vault.biometricEnabled,
                        onCheckedChange = { checked ->
                            if (!checked) {
                                viewModel.onDisableBiometrics()
                            } else if (hostActivity != null && session != null) {
                                biometricAuthManager.enrollWithBiometricPrompt(
                                    activity = hostActivity,
                                    session = session,
                                    onResult = { res ->
                                        res.fold(
                                            onSuccess = { viewModel.onBiometricEnrollSuccess() },
                                            onFailure = { err ->
                                                viewModel.onBiometricError(
                                                    err.message ?: "No se pudo activar la biometría."
                                                )
                                            }
                                        )
                                    }
                                )
                            } else {
                                viewModel.onBiometricError("No se encontró una sesión activa para vincular.")
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = FigmaPrimaryInk,
                            checkedTrackColor = FigmaLowAccent
                        )
                    )
                }

                // Toggle 2: Lock on app resume
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bloquear al volver a la app",
                            color = FigmaPrimaryWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pide verificación biométrica al reabrir desde segundo plano",
                            color = FigmaInkMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    Switch(
                        checked = state.vault.lockOnResume,
                        enabled = state.vault.biometricEnabled,
                        onCheckedChange = viewModel::toggleLockOnResume,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = FigmaPrimaryInk,
                            checkedTrackColor = FigmaLowAccent
                        )
                    )
                }

                if (state.capability == BiometricCapability.NONE_ENROLLED) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(biometricAuthManager.buildEnrollSettingsIntent())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FigmaPrimaryWhite,
                            contentColor = FigmaPrimaryInk
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Configurar biometría en Ajustes del sistema", fontWeight = FontWeight.Bold)
                    }
                } else if (hardwareUsable) {
                    OutlinedButton(
                        onClick = {
                            if (hostActivity != null) {
                                biometricAuthManager.verifyIdentityOnly(
                                    activity = hostActivity,
                                    onSuccess = viewModel::onBiometricTestSuccess,
                                    onError = viewModel::onBiometricError
                                )
                            }
                        },
                        border = BorderStroke(1.dp, FigmaSubtleBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Probar verificación biométrica", color = FigmaPrimaryWhite)
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Caché local Room SQLite", color = FigmaInkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${state.cachedCount} vulnerabilidades disponibles offline", color = FigmaInkMuted, fontSize = 11.5.sp)
                    }
                    TextButton(onClick = viewModel::refreshCacheCount) {
                        Text("Sincronizar", color = FigmaLowAccent, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // Notifications Sheet
    if (state.showNotificationsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setNotificationsSheetVisible(false) },
            sheetState = sheetState,
            containerColor = FigmaCardSurface,
            contentColor = FigmaInkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(notifTitle, color = FigmaPrimaryWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Alertas críticas (CVSS ≥ 9.0)", color = FigmaInkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Avisos inmediatos ante riesgos críticos DORA", color = FigmaInkMuted, fontSize = 12.sp)
                    }
                    Switch(
                        checked = state.vault.notifyCritical,
                        onCheckedChange = viewModel::toggleNotifyCritical,
                        colors = SwitchDefaults.colors(checkedThumbColor = FigmaPrimaryInk, checkedTrackColor = FigmaLowAccent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cambios de estado y cierre", color = FigmaInkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Notificaciones de auditoría en remediación", color = FigmaInkMuted, fontSize = 12.sp)
                    }
                    Switch(
                        checked = state.vault.notifyStatus,
                        onCheckedChange = viewModel::toggleNotifyStatus,
                        colors = SwitchDefaults.colors(checkedThumbColor = FigmaPrimaryInk, checkedTrackColor = FigmaLowAccent)
                    )
                }
            }
        }
    }

    // RBAC Info Sheet
    if (state.showRoleInfoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setRoleInfoSheetVisible(false) },
            sheetState = sheetState,
            containerColor = FigmaCardSurface,
            contentColor = FigmaInkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(sectionTitle, color = FigmaPrimaryWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (role == "ADMIN") {
                        "Matriz de control de acceso RBAC (Reglamento UE 2022/2554 - DORA):"
                    } else {
                        "Tu cuenta de cliente dispone de acceso de solo lectura para consultar informes de resiliencia y proveedores TIC sin capacidad de modificación."
                    },
                    color = FigmaInkMuted,
                    fontSize = 13.sp
                )
                RolePermissionCard("ADMIN · Administrador", "Control total, cierre formal CERRADA, exportación PDF/CSV y proveedores TIC.")
                RolePermissionCard("ANALYST · Analista", "Registro CVSS, cambios de estado a RESUELTA, comentarios y exportación.")
                RolePermissionCard("VIEWER · Lector", "Consulta de KPIs, informes y evidencias DORA (solo lectura).")
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    showChevron: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = FigmaPrimaryWhite,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = FigmaInkMuted,
                fontSize = 12.sp
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = FigmaInkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RolePermissionCard(title: String, description: String) {
    Surface(
        color = Color(0xFF26282E),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FigmaSubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = FigmaPrimaryWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(description, color = FigmaInkMuted, fontSize = 11.5.sp)
        }
    }
}
