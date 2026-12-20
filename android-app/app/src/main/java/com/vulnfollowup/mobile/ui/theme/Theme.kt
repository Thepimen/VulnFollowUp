package com.vulnfollowup.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Exact pixel-sampled Figma OLED Dark Palette (VulnFollowUp 9-screen mobile prototype)
val FigmaBackground = Color(0xFF0C0D10)
val FigmaLoginBackground = Color(0xFF0A0A0C)
val FigmaCardSurface = Color(0xFF1E1F23)
val FigmaElevatedSurface = Color(0xFF282A2F)
val FigmaSubtleBorder = Color(0xFF31333A)
val FigmaNavContainer = Color(0xFF1A1B1F)
val FigmaNavActivePill = Color(0xFF2E3036)
val FigmaNavBorder = Color(0xFF2C2E34)

val FigmaPrimaryWhite = Color(0xFFFFFFFF)
val FigmaPrimaryInk = Color(0xFF0B0C0F)
val FigmaInkPrimary = Color(0xFFF5F6F8)
val FigmaInkSecondary = Color(0xFFC8CBD3)
val FigmaInkMuted = Color(0xFF8C909B)

val FigmaCriticalAccent = Color(0xFFE83864)
val FigmaCriticalBg = Color(0xFF372229)
val FigmaHighAccent = Color(0xFFE0806C)
val FigmaHighBg = Color(0xFF3C312F)
val FigmaMediumAccent = Color(0xFFD0D078)
val FigmaMediumBg = Color(0xFF39392B)
val FigmaLowAccent = Color(0xFF34C8A8)
val FigmaLowBg = Color(0xFF273936)

val FigmaLogoutBg = Color(0xFF211117)
val FigmaLogoutBorder = Color(0xFF451F2C)

// Backwards-compatible aliases kept for shared screens & components
val ObsidianGround = FigmaBackground
val ObsidianSurface = FigmaCardSurface
val ObsidianElevated = FigmaElevatedSurface
val BrandSapphire = Color(0xFF2E3036)
val BrandOcean = FigmaLowAccent
val BrandJade = FigmaLowAccent
val BrandJadeInk = FigmaPrimaryInk
val InkPrimary = FigmaInkPrimary
val InkSecondary = FigmaInkSecondary
val InkMuted = FigmaInkMuted

val SevCriticalBorder = FigmaCriticalAccent
val SevCriticalBg = FigmaCriticalBg
val SevHighBorder = FigmaHighAccent
val SevHighBg = FigmaHighBg
val SevMediumBorder = FigmaMediumAccent
val SevMediumBg = FigmaMediumBg
val SevLowBorder = FigmaLowAccent
val SevLowBg = FigmaLowBg

private val DarkColors = darkColorScheme(
    primary = FigmaPrimaryWhite,
    onPrimary = FigmaPrimaryInk,
    secondary = FigmaLowAccent,
    onSecondary = FigmaPrimaryInk,
    tertiary = FigmaHighAccent,
    onTertiary = FigmaPrimaryInk,
    background = FigmaBackground,
    onBackground = FigmaInkPrimary,
    surface = FigmaCardSurface,
    onSurface = FigmaInkPrimary,
    surfaceVariant = FigmaElevatedSurface,
    onSurfaceVariant = FigmaInkSecondary,
    outline = FigmaSubtleBorder,
    error = FigmaCriticalAccent,
    onError = Color.White
)

private val LightColors = lightColorScheme(
    primary = FigmaPrimaryInk,
    onPrimary = Color.White,
    secondary = Color(0xFF157F6A),
    onSecondary = Color.White,
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF0B1120),
    surface = Color.White,
    onSurface = Color(0xFF0B1120),
    surfaceVariant = Color(0xFFEAEFF8),
    onSurfaceVariant = Color(0xFF2E3B52)
)

@Composable
fun VulnFollowUpTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
