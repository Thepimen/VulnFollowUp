package com.vulnfollowup.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Unified Obsidian + Sapphire (#0042AC) / Ocean (#00D3FB) / Neon Jade (#83FD80) Palette (WCAG 2.1 AA)
val ObsidianGround = Color(0xFF0A0E1A)
val ObsidianSurface = Color(0xFF111727)
val ObsidianElevated = Color(0xFF171F34)
val BrandSapphire = Color(0xFF0042AC)
val BrandOcean = Color(0xFF00D3FB)
val BrandJade = Color(0xFF83FD80)
val BrandJadeInk = Color(0xFF07110A)
val InkPrimary = Color(0xFFF4F7FF)
val InkSecondary = Color(0xFFC7D3E8)
val InkMuted = Color(0xFF8C9CB8)

val SevCriticalBorder = Color(0xFFFB7185)
val SevCriticalBg = Color(0xFF331320)
val SevHighBorder = Color(0xFFFB923C)
val SevHighBg = Color(0xFF331D12)
val SevMediumBorder = Color(0xFF00D3FB)
val SevMediumBg = Color(0xFF0D2736)
val SevLowBorder = Color(0xFF83FD80)
val SevLowBg = Color(0xFF102A1B)

private val DarkColors = darkColorScheme(
    primary = BrandJade,
    onPrimary = BrandJadeInk,
    secondary = BrandOcean,
    onSecondary = BrandJadeInk,
    tertiary = BrandSapphire,
    onTertiary = InkPrimary,
    background = ObsidianGround,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkSecondary,
    error = SevCriticalBorder,
    onError = Color(0xFF2B060E)
)

private val LightColors = lightColorScheme(
    primary = BrandSapphire,
    onPrimary = Color.White,
    secondary = Color(0xFF0077A8),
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
