package com.vulnfollowup.mobile.ui.login

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.security.BiometricAuthManager
import com.vulnfollowup.mobile.ui.components.BiometricScanIcon
import com.vulnfollowup.mobile.ui.components.VulnFollowUpLogo
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalAccent
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalBg
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLoginBackground
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaLowBg
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

/**
 * Screen 01 · Acceso — Exact Figma glassmorphism OLED dark login with ambient glow
 * lighting and native `BiometricPrompt` + Android Keystore unlock button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    biometricAuthManager: BiometricAuthManager?,
    hostActivity: FragmentActivity?,
    onLoginSuccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val triggerBiometrics = {
        if (biometricAuthManager == null || hostActivity == null) {
            viewModel.onBiometricError("El módulo biométrico no está disponible en esta pantalla.")
        } else {
            biometricAuthManager.authenticateAndUnlockSession(
                activity = hostActivity,
                onSuccess = { session -> viewModel.onBiometricUnlocked(session, onLoginSuccess) },
                onError = { err -> viewModel.onBiometricError(err) }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FigmaLoginBackground)
    ) {
        AnimatedLoginOrbsBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            VulnFollowUpLogo(compact = false)

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Inicia sesión para continuar",
                color = Color(0xFFB4B7C0),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Frosted Glassmorphism Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF343842).copy(alpha = 0.54f),
                                Color(0xFF262A32).copy(alpha = 0.52f),
                                Color(0xFF1D2026).copy(alpha = 0.64f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(900f, 1200f)
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(horizontal = 22.dp, vertical = 26.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Iniciar Sesión",
                        color = FigmaPrimaryWhite,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    if (!state.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = FigmaCriticalBg.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, FigmaCriticalAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = state.errorMessage ?: "",
                                color = Color(0xFFFFD9E2),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Usuario o Email
                    Text(
                        text = "Usuario o Email",
                        color = FigmaInkPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassInputField(
                        value = state.username,
                        onValueChange = viewModel::onUsernameChanged,
                        placeholder = "nombre@empresa.com",
                        enabled = !state.isLoading,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = null,
                                tint = Color(0xFFD0D3DC),
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Contraseña
                    Text(
                        text = "Contraseña",
                        color = FigmaInkPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassInputField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChanged,
                        placeholder = "••••••••••",
                        enabled = !state.isLoading,
                        isPassword = true,
                        passwordVisible = showPassword,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = Color(0xFFD0D3DC),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (showPassword) {
                                        "Ocultar contraseña"
                                    } else {
                                        "Mostrar contraseña"
                                    },
                                    tint = Color(0xFFD0D3DC),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submitLogin(onLoginSuccess) }
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "¿Olvidaste tu contraseña?",
                            color = Color(0xFFD7DAE2),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.setHelpSheetVisible(true) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = { viewModel.submitLogin(onLoginSuccess) },
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FigmaPrimaryWhite,
                            contentColor = FigmaPrimaryInk,
                            disabledContainerColor = FigmaPrimaryWhite.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.2.dp,
                                color = FigmaPrimaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = "Iniciar sesión",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Circular Biometric Button
            Surface(
                modifier = Modifier
                    .size(58.dp)
                    .semantics { contentDescription = "Acceder con datos biométricos" },
                onClick = triggerBiometrics,
                shape = CircleShape,
                color = Color(0xFF1E2025).copy(alpha = 0.9f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BiometricScanIcon(
                        tint = Color(0xFFF1F3F7),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "O accede con datos biométricos",
                color = Color(0xFF9EA2AD),
                fontSize = 12.sp,
                modifier = Modifier.clickable { triggerBiometrics() }
            )

            if (!state.biometricNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = FigmaCardSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FigmaSubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.biometricNotice ?: "",
                            color = FigmaInkSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.showEnrollSettingsShortcut && biometricAuthManager != null) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                biometricAuthManager.buildEnrollSettingsIntent()
                                            )
                                        }
                                    }
                                ) {
                                    Text("Abrir Ajustes del sistema", color = FigmaLowAccent, fontSize = 12.sp)
                                }
                            }
                            TextButton(onClick = viewModel::dismissBiometricNotice) {
                                Text("Entendido", color = FigmaInkMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (state.showHelpSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setHelpSheetVisible(false) },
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
                Text(
                    text = "Recuperación y cuentas de prueba",
                    color = FigmaInkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Por cumplimiento DORA, el restablecimiento de contraseñas se gestiona con el administrador IAM de tu entidad. Para probar los 3 perfiles RBAC, pulsa cualquiera:",
                    color = FigmaInkMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                DemoRolePresetCard(
                    title = "Alejandro Martín",
                    subtitle = "alejandro@empresa.com",
                    badgeText = "Admin",
                    badgeBg = Color(0xFF31333A),
                    badgeInk = FigmaInkPrimary,
                    onClick = { viewModel.applySeedPreset("alejandro@empresa.com", "AdminDora#2026!") }
                )
                DemoRolePresetCard(
                    title = "Elena Silva",
                    subtitle = "elena.silva@empresa.com",
                    badgeText = "Analista",
                    badgeBg = FigmaLowBg,
                    badgeInk = FigmaLowAccent,
                    onClick = { viewModel.applySeedPreset("elena.silva@empresa.com", "AnalystSoc#2026!") }
                )
                DemoRolePresetCard(
                    title = "Carlos Méndez",
                    subtitle = "carlos.mendez@cliente-fin.com",
                    badgeText = "Lector",
                    badgeBg = Color(0xFF282A30),
                    badgeInk = FigmaInkSecondary,
                    onClick = { viewModel.applySeedPreset("carlos.mendez@cliente-fin.com", "ViewerDora#2026!") }
                )
            }
        }
    }
}

@Composable
private fun AnimatedLoginOrbsBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    val progress: Float = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "figmaLoginOrbs")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 4000,
                    easing = CubicBezierEasing(0.42f, 0.0f, 0.58f, 1.0f)
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbSeparation"
        ).value
    } else {
        0f
    }

    val orbColor = Color(0xFFF5F7FF)
    val orbAlpha = 0.62f + (0.44f - 0.62f) * progress

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .blur(radius = 68.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
        ) {
            val orb1X = size.width * (0.85f + (0.50f - 0.85f) * progress)
            val orb1Y = size.height * (0.33f + (0.50f - 0.33f) * progress)
            val orb2X = size.width * (0.15f + (0.50f - 0.15f) * progress)
            val orb2Y = size.height * (0.67f + (0.50f - 0.67f) * progress)
            val radius = size.width * (0.25f + 0.03f * progress)

            drawCircle(
                color = orbColor.copy(alpha = orbAlpha),
                radius = radius,
                center = Offset(orb1X, orb1Y)
            )
            drawCircle(
                color = orbColor.copy(alpha = orbAlpha),
                radius = radius,
                center = Offset(orb2X, orb2Y)
            )
        }
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            val orb1Center = Offset(
                x = size.width * (0.85f + (0.50f - 0.85f) * progress),
                y = size.height * (0.33f + (0.50f - 0.33f) * progress)
            )
            val orb2Center = Offset(
                x = size.width * (0.15f + (0.50f - 0.15f) * progress),
                y = size.height * (0.67f + (0.50f - 0.67f) * progress)
            )
            val glowRadius = size.width * (0.56f + 0.06f * progress)

            listOf(orb1Center, orb2Center).forEach { center ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orbColor.copy(alpha = orbAlpha * 0.82f),
                            orbColor.copy(alpha = orbAlpha * 0.45f),
                            orbColor.copy(alpha = orbAlpha * 0.14f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )
            }
        }
    }
}

@Composable
private fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    leadingIcon: @Composable () -> Unit,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val transformation = if (isPassword && !passwordVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    Surface(
        color = Color(0xFF4A4E5A).copy(alpha = 0.42f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = if (trailingIcon != null) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon()
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFFC2C6D0).copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = FigmaPrimaryWhite,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(FigmaPrimaryWhite),
                    visualTransformation = transformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}

@Composable
private fun DemoRolePresetCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeInk: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF26282E),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, FigmaSubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = FigmaInkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = FigmaInkMuted, fontSize = 12.sp)
            }
            Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = badgeText,
                    color = badgeInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
