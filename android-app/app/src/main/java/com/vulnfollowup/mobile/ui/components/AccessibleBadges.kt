package com.vulnfollowup.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vulnfollowup.mobile.ui.theme.BrandJade
import com.vulnfollowup.mobile.ui.theme.BrandOcean
import com.vulnfollowup.mobile.ui.theme.InkSecondary
import com.vulnfollowup.mobile.ui.theme.ObsidianElevated
import com.vulnfollowup.mobile.ui.theme.SevCriticalBg
import com.vulnfollowup.mobile.ui.theme.SevCriticalBorder
import com.vulnfollowup.mobile.ui.theme.SevHighBg
import com.vulnfollowup.mobile.ui.theme.SevHighBorder
import com.vulnfollowup.mobile.ui.theme.SevLowBg
import com.vulnfollowup.mobile.ui.theme.SevLowBorder
import com.vulnfollowup.mobile.ui.theme.SevMediumBg
import com.vulnfollowup.mobile.ui.theme.SevMediumBorder
import java.util.Locale

private data class BadgeVisual(
    val bg: Color,
    val border: Color,
    val ink: Color,
    val icon: ImageVector
)

/**
 * WCAG 2.1 Level AA accessible CVSS severity badge combining Icon + Text + TalkBack label
 * (never relies on color alone).
 */
@Composable
fun SeverityBadge(
    severity: String,
    score: Double? = null,
    version: String? = null,
    modifier: Modifier = Modifier
) {
    val visual = when (severity.uppercase(Locale.ROOT)) {
        "CRITICAL" -> BadgeVisual(SevCriticalBg, SevCriticalBorder, Color(0xFFFFE4E6), Icons.Default.Error)
        "HIGH" -> BadgeVisual(SevHighBg, SevHighBorder, Color(0xFFFFEDD5), Icons.Default.Warning)
        "MEDIUM" -> BadgeVisual(SevMediumBg, SevMediumBorder, Color(0xFFCFFAFE), Icons.Default.Info)
        "LOW" -> BadgeVisual(SevLowBg, SevLowBorder, Color(0xFFDCFCE7), Icons.Default.CheckCircle)
        else -> BadgeVisual(ObsidianElevated, InkSecondary, InkSecondary, Icons.Default.Info)
    }

    val scoreText = score?.let { String.format(Locale.US, "%.1f", it) }
    val label = buildString {
        append(severity.uppercase(Locale.ROOT))
        if (scoreText != null) append(" · $scoreText")
        if (!version.isNullOrBlank()) append(" (v$version)")
    }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Severidad $severity" +
                (scoreText?.let { ", puntuación CVSS $it" } ?: "")
        },
        color = visual.bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, visual.border)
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
                modifier = Modifier.size(14.dp)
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
        "ABIERTA" -> BadgeVisual(SevCriticalBg, SevCriticalBorder, Color(0xFFFFE4E6), Icons.Default.Error)
        "PENDIENTE DE REMEDIACIÓN" -> BadgeVisual(
            Color(0xFF2E2610),
            Color(0xFFFACC15),
            Color(0xFFFEF9C3),
            Icons.Default.Schedule
        )
        "RESUELTA" -> BadgeVisual(SevMediumBg, BrandOcean, Color(0xFFCFFAFE), Icons.Default.TaskAlt)
        "CERRADA" -> BadgeVisual(SevLowBg, BrandJade, Color(0xFFDCFCE7), Icons.Default.Lock)
        else -> BadgeVisual(ObsidianElevated, InkSecondary, InkSecondary, Icons.Default.Info)
    }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Estado del ciclo de vida: $status"
        },
        color = visual.bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, visual.border)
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
