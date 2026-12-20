package com.vulnfollowup.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalAccent
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalBg
import com.vulnfollowup.mobile.ui.theme.FigmaHighAccent
import com.vulnfollowup.mobile.ui.theme.FigmaHighBg
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaLowBg
import com.vulnfollowup.mobile.ui.theme.FigmaMediumAccent
import com.vulnfollowup.mobile.ui.theme.FigmaMediumBg
import com.vulnfollowup.mobile.ui.theme.ObsidianElevated
import java.util.Locale

private data class BadgeVisual(
    val bg: Color,
    val border: Color,
    val ink: Color,
    val icon: ImageVector
)

fun severitySpanishLabel(severity: String): String = when (severity.uppercase(Locale.ROOT)) {
    "CRITICAL" -> "Crítica"
    "HIGH" -> "Alta"
    "MEDIUM" -> "Media"
    "LOW" -> "Baja"
    else -> severity
}

fun severityAccentColor(severity: String): Color = when (severity.uppercase(Locale.ROOT)) {
    "CRITICAL" -> FigmaCriticalAccent
    "HIGH" -> FigmaHighAccent
    "MEDIUM" -> FigmaMediumAccent
    "LOW" -> FigmaLowAccent
    else -> FigmaInkMuted
}

fun severityBadgeBg(severity: String): Color = when (severity.uppercase(Locale.ROOT)) {
    "CRITICAL" -> FigmaCriticalBg
    "HIGH" -> FigmaHighBg
    "MEDIUM" -> FigmaMediumBg
    "LOW" -> FigmaLowBg
    else -> ObsidianElevated
}

/**
 * Exact Figma pill badge (`Crítica`, `Alta`, `Media`, `Baja`) matching `02-inicio`,
 * `03-informes`, and `07-mensajes` with WCAG 2.1 AA semantics.
 */
@Composable
fun FigmaSeverityBadge(
    severity: String,
    score: Double? = null,
    modifier: Modifier = Modifier
) {
    val label = severitySpanishLabel(severity)
    val bg = severityBadgeBg(severity)
    val ink = severityAccentColor(severity)
    val scoreText = score?.let { String.format(Locale.US, "%.1f", it) }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Severidad $label" + (scoreText?.let { ", CVSS $it" } ?: "")
        },
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            color = ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Status dot + short Spanish label matching `03-informes.png` (`• Pendiente`, `• Resuelta`, etc.).
 */
@Composable
fun FigmaStatusInline(
    status: String,
    modifier: Modifier = Modifier
) {
    val (label, dotColor, textColor) = when (status.uppercase(Locale.ROOT)) {
        "ABIERTA" -> Triple("En revisión", Color(0xFFB7BAC2), FigmaInkSecondary)
        "PENDIENTE DE REMEDIACIÓN" -> Triple("Pendiente", Color(0xFFE4E6EC), Color(0xFFEAECEF))
        "RESUELTA" -> Triple("Resuelta", FigmaLowAccent, FigmaLowAccent)
        "CERRADA" -> Triple("Cerrada", FigmaLowAccent, FigmaLowAccent)
        else -> Triple(status, FigmaInkMuted, FigmaInkSecondary)
    }

    Row(
        modifier = modifier.semantics { contentDescription = "Estado: $status" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * WCAG 2.1 Level AA accessible CVSS severity badge combining Icon + Text + TalkBack label
 * (used on detail views).
 */
@Composable
fun SeverityBadge(
    severity: String,
    score: Double? = null,
    version: String? = null,
    modifier: Modifier = Modifier
) {
    val visual = when (severity.uppercase(Locale.ROOT)) {
        "CRITICAL" -> BadgeVisual(FigmaCriticalBg, FigmaCriticalAccent, FigmaCriticalAccent, Icons.Default.Error)
        "HIGH" -> BadgeVisual(FigmaHighBg, FigmaHighAccent, FigmaHighAccent, Icons.Default.Warning)
        "MEDIUM" -> BadgeVisual(FigmaMediumBg, FigmaMediumAccent, FigmaMediumAccent, Icons.Default.Info)
        "LOW" -> BadgeVisual(FigmaLowBg, FigmaLowAccent, FigmaLowAccent, Icons.Default.CheckCircle)
        else -> BadgeVisual(ObsidianElevated, FigmaInkSecondary, FigmaInkSecondary, Icons.Default.Info)
    }

    val scoreText = score?.let { String.format(Locale.US, "%.1f", it) }
    val label = buildString {
        append(severitySpanishLabel(severity).uppercase(Locale.ROOT))
        if (scoreText != null) append(" · $scoreText")
        if (!version.isNullOrBlank()) append(" (v$version)")
    }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Severidad ${severitySpanishLabel(severity)}" +
                (scoreText?.let { ", puntuación CVSS $it" } ?: "")
        },
        color = visual.bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, visual.border.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.border,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = visual.ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * WCAG 2.1 Level AA accessible lifecycle status badge (Icon + Text + TalkBack description).
 */
@Composable
fun StatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val visual = when (status.uppercase(Locale.ROOT)) {
        "ABIERTA" -> BadgeVisual(FigmaCriticalBg, FigmaCriticalAccent, FigmaCriticalAccent, Icons.Default.Error)
        "PENDIENTE DE REMEDIACIÓN" -> BadgeVisual(FigmaHighBg, FigmaHighAccent, FigmaHighAccent, Icons.Default.Schedule)
        "RESUELTA" -> BadgeVisual(FigmaLowBg, FigmaLowAccent, FigmaLowAccent, Icons.Default.TaskAlt)
        "CERRADA" -> BadgeVisual(FigmaLowBg, FigmaLowAccent, FigmaLowAccent, Icons.Default.Lock)
        else -> BadgeVisual(ObsidianElevated, FigmaInkSecondary, FigmaInkSecondary, Icons.Default.Info)
    }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Estado del ciclo de vida: $status"
        },
        color = visual.bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, visual.border.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.border,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = status,
                color = visual.ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
