package com.vulnfollowup.mobile.ui.vulnerabilities

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vulnfollowup.mobile.ui.components.TableOutlineIcon
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

/**
 * Screen 06 · Exportar informe — Exact modal bottom sheet matching `06-exportar-informe.png`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportReportBottomSheet(
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    isViewerReadOnly: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1F2024),
        contentColor = FigmaInkPrimary,
        scrimColor = Color.Black.copy(alpha = 0.70f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(38.dp)
                    .height(4.dp)
            ) {
                Surface(
                    color = Color(0xFF636670),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                ) {}
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(top = 8.dp, bottom = 34.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Exportar informe",
                        color = FigmaPrimaryWhite,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Elige el formato de tu informe.",
                        color = FigmaInkMuted,
                        fontSize = 13.sp
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = Color(0xFF2D2E34),
                    border = BorderStroke(1.dp, FigmaSubtleBorder),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cerrar ventana de exportación",
                            tint = FigmaInkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (isViewerReadOnly) {
                Surface(
                    color = Color(0xFF372229),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFE83864).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = "Rol Lector (403 DORA): la exportación de informes ejecutivos está reservada a Administrador y Analista.",
                        color = Color(0xFFFFD6E0),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ExportOptionWhiteCard(
                title = "Exportar a PDF",
                subtitle = "Documento listo para compartir",
                enabled = !isViewerReadOnly,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = FigmaPrimaryInk,
                        modifier = Modifier.size(22.dp)
                    )
                },
                onClick = onExportPdf
            )

            Spacer(modifier = Modifier.height(12.dp))

            ExportOptionWhiteCard(
                title = "Exportar a CSV",
                subtitle = "Datos para analizar en tu hoja de cálculo",
                enabled = !isViewerReadOnly,
                leadingIcon = {
                    TableOutlineIcon(
                        tint = FigmaPrimaryInk,
                        modifier = Modifier.size(21.dp)
                    )
                },
                onClick = onExportCsv
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Se aplicarán los filtros seleccionados.",
                color = FigmaInkMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ExportOptionWhiteCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    leadingIcon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) FigmaPrimaryWhite else Color(0xFF35373E),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon()
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (enabled) FigmaPrimaryInk else FigmaInkMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (enabled) Color(0xFF6B6F79) else FigmaInkMuted,
                    fontSize = 11.5.sp
                )
            }
            Icon(
                imageVector = Icons.Outlined.FileDownload,
                contentDescription = null,
                tint = if (enabled) FigmaPrimaryInk else FigmaInkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
