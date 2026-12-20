package com.vulnfollowup.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vulnfollowup.mobile.R
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaNavActivePill
import com.vulnfollowup.mobile.ui.theme.FigmaNavBorder
import com.vulnfollowup.mobile.ui.theme.FigmaNavContainer
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

enum class MainTab(val route: String, val label: String) {
    HOME("home", "Inicio"),
    REPORTS("reports", "Informes"),
    ASSISTANT("assistant", "AI Assistant"),
    MESSAGES("messages", "Mensajes")
}

/**
 * Exact Figma VulnFollowUp mark: white circle with bold dark V-check + "ulnFollowUp" wordmark.
 */
@Composable
fun VulnFollowUpLogo(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val circleSize = if (compact) 28.dp else 44.dp
    val fontSize = if (compact) 18.sp else 30.sp
    val spacing = if (compact) 7.dp else 10.dp

    Row(
        modifier = modifier.semantics { contentDescription = "VulnFollowUp" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(FigmaPrimaryWhite),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(if (compact) 6.dp else 10.dp)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.42f)
                    lineTo(w * 0.44f, h * 0.84f)
                    lineTo(w * 0.86f, h * 0.14f)
                }
                drawPath(
                    path = path,
                    color = FigmaPrimaryInk,
                    style = Stroke(
                        width = w * 0.18f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("uln") }
                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("Follow") }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("Up") }
            },
            color = FigmaInkPrimary,
            fontSize = fontSize,
            letterSpacing = (-0.5).sp
        )
    }
}

/**
 * Custom Face/Biometric scan icon matching `01-acceso.png` (4 corner brackets + eyes + smile).
 */
@Composable
fun BiometricScanIcon(
    tint: Color = FigmaInkPrimary,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val b = w * 0.23f
        val pad = w * 0.08f

        // Top-left bracket
        drawPath(Path().apply {
            moveTo(pad, pad + b)
            lineTo(pad, pad + w * 0.07f)
            quadraticTo(pad, pad, pad + w * 0.07f, pad)
            lineTo(pad + b, pad)
        }, color = tint, style = stroke)

        // Top-right bracket
        drawPath(Path().apply {
            moveTo(w - pad - b, pad)
            lineTo(w - pad - w * 0.07f, pad)
            quadraticTo(w - pad, pad, w - pad, pad + w * 0.07f)
            lineTo(w - pad, pad + b)
        }, color = tint, style = stroke)

        // Bottom-left bracket
        drawPath(Path().apply {
            moveTo(pad, h - pad - b)
            lineTo(pad, h - pad - w * 0.07f)
            quadraticTo(pad, h - pad, pad + w * 0.07f, h - pad)
            lineTo(pad + b, h - pad)
        }, color = tint, style = stroke)

        // Bottom-right bracket
        drawPath(Path().apply {
            moveTo(w - pad - b, h - pad)
            lineTo(w - pad - w * 0.07f, h - pad)
            quadraticTo(w - pad, h - pad, w - pad, h - pad - w * 0.07f)
            lineTo(w - pad, h - pad - b)
        }, color = tint, style = stroke)

        // Eyes
        drawLine(tint, Offset(w * 0.36f, h * 0.34f), Offset(w * 0.36f, h * 0.43f), strokeWidth = w * 0.075f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.64f, h * 0.34f), Offset(w * 0.64f, h * 0.43f), strokeWidth = w * 0.075f, cap = StrokeCap.Round)
        // Nose
        drawPath(Path().apply {
            moveTo(w * 0.50f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.54f)
            lineTo(w * 0.46f, h * 0.54f)
        }, color = tint, style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Smile
        drawPath(Path().apply {
            moveTo(w * 0.35f, h * 0.66f)
            quadraticTo(w * 0.50f, h * 0.78f, w * 0.65f, h * 0.66f)
        }, color = tint, style = stroke)
    }
}

/**
 * Custom 4-point sparkle star + mini sparkle matching `04-ai-assistant.png` and bottom nav.
 */
@Composable
fun SparkleStarIcon(
    tint: Color = FigmaInkPrimary,
    filled: Boolean = false,
    showMiniStar: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = if (showMiniStar) w * 0.44f else w * 0.50f
        val cy = if (showMiniStar) h * 0.54f else h * 0.50f
        val r = if (showMiniStar) w * 0.38f else w * 0.42f
        val inner = r * 0.25f

        val mainStar = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + inner * 0.3f, cy - inner * 0.3f, cx + r, cy)
            quadraticTo(cx + inner * 0.3f, cy + inner * 0.3f, cx, cy + r)
            quadraticTo(cx - inner * 0.3f, cy + inner * 0.3f, cx - r, cy)
            quadraticTo(cx - inner * 0.3f, cy - inner * 0.3f, cx, cy - r)
            close()
        }
        if (filled) {
            drawPath(mainStar, color = tint)
        } else {
            drawPath(mainStar, color = tint, style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
        }

        if (showMiniStar) {
            val mx = w * 0.80f
            val my = h * 0.20f
            val mr = w * 0.14f
            drawLine(tint, Offset(mx, my - mr), Offset(mx, my + mr), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
            drawLine(tint, Offset(mx - mr, my), Offset(mx + mr, my), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        }
    }
}

/**
 * Role-specific circular avatar matching Figma screens `02-inicio`, `05-ajustes-admin`,
 * `08-ajustes-analista`, and `09-ajustes-lector`.
 */
@Composable
fun ProfileAvatar(
    role: String,
    size: Dp = 36.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clickModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }

    if (role.equals("ADMIN", ignoreCase = true)) {
        Image(
            painter = painterResource(id = R.drawable.avatar_admin),
            contentDescription = "Perfil de usuario, abrir Ajustes",
            contentScale = ContentScale.Crop,
            modifier = clickModifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Surface(
            modifier = clickModifier
                .size(size)
                .semantics { contentDescription = "Perfil de usuario, abrir Ajustes" },
            shape = CircleShape,
            color = Color(0xFF323338),
            border = BorderStroke(1.dp, FigmaSubtleBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (size <= 44.dp) {
                    Text(
                        text = if (role.equals("ANALYST", ignoreCase = true)) "ES" else "CM",
                        color = FigmaInkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Floating stadium pill bottom navigation bar matching all Figma operational screens.
 * Pass `selectedTab = null` on Ajustes (`05`, `08`, `09`) so all 4 tabs appear unselected.
 */
@Composable
fun FigmaBottomNavBar(
    selectedTab: MainTab?,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(34.dp),
            color = FigmaNavContainer.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, FigmaNavBorder),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MainTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val contentColor = if (isSelected) FigmaInkPrimary else FigmaInkMuted
                    val interaction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(29.dp))
                            .background(if (isSelected) FigmaNavActivePill else Color.Transparent)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onTabSelected(tab) }
                            )
                            .semantics { contentDescription = tab.label },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (tab) {
                                MainTab.HOME -> Icon(
                                    imageVector = if (isSelected) Icons.Rounded.GridView else Icons.Outlined.GridView,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                MainTab.REPORTS -> Icon(
                                    imageVector = if (isSelected) Icons.Rounded.Description else Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                MainTab.ASSISTANT -> SparkleStarIcon(
                                    tint = contentColor,
                                    filled = isSelected,
                                    showMiniStar = false,
                                    modifier = Modifier.size(21.dp)
                                )
                                MainTab.MESSAGES -> Icon(
                                    imageVector = if (isSelected) Icons.Rounded.Mail else Icons.Outlined.Mail,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                color = contentColor,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tiny export-box / file-table vector used inside `06-exportar-informe.png`.
 */
@Composable
fun TableOutlineIcon(
    tint: Color = FigmaPrimaryInk,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.1f, h * 0.12f),
            size = Size(w * 0.8f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
            style = stroke
        )
        drawLine(tint, Offset(w * 0.1f, h * 0.36f), Offset(w * 0.9f, h * 0.36f), strokeWidth = w * 0.075f)
        drawLine(tint, Offset(w * 0.1f, h * 0.62f), Offset(w * 0.9f, h * 0.62f), strokeWidth = w * 0.075f)
        drawLine(tint, Offset(w * 0.42f, h * 0.36f), Offset(w * 0.42f, h * 0.88f), strokeWidth = w * 0.075f)
    }
}
