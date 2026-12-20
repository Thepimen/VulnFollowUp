package com.vulnfollowup.mobile.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.repository.DashboardOverview
import com.vulnfollowup.mobile.ui.components.FigmaSeverityBadge
import com.vulnfollowup.mobile.ui.components.ProfileAvatar
import com.vulnfollowup.mobile.ui.components.VulnFollowUpLogo
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaCriticalAccent
import com.vulnfollowup.mobile.ui.theme.FigmaHighAccent
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaMediumAccent
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Screen 02 · Inicio — Executive KPI bento grid, 4-segment severity donut + bars,
 * and latest findings matching `02-inicio.png`.
 */
@Composable
fun HomeScreen(
    session: UserSession?,
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenDetail: (Int) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val todayFormatted = remember {
        val formatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale("es", "ES"))
        LocalDate.now().format(formatter).replaceFirstChar { it.titlecase(Locale("es", "ES")) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FigmaBackground)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Logo + role pill + profile avatar -> Ajustes
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    VulnFollowUpLogo(compact = true)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color(0xFF28292E),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = session?.shortRoleBadge ?: "Lector",
                                color = FigmaInkPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        ProfileAvatar(
                            role = session?.role ?: "VIEWER",
                            size = 38.dp,
                            onClick = onOpenSettings
                        )
                    }
                }
            }

            // Greeting
            item {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Hola, ${session?.firstName ?: "Alejandro"}",
                        color = FigmaPrimaryWhite,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = todayFormatted,
                        color = FigmaInkMuted,
                        fontSize = 13.sp
                    )
                }
            }

            when {
                state.isLoading && state.overview == null -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = FigmaPrimaryWhite)
                        }
                    }
                }

                state.overview == null -> {
                    item {
                        Surface(
                            color = FigmaCardSurface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, FigmaSubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = state.errorMessage ?: "Sin datos disponibles.",
                                    color = FigmaInkSecondary,
                                    fontSize = 13.sp
                                )
                                Button(
                                    onClick = viewModel::refresh,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FigmaPrimaryWhite,
                                        contentColor = FigmaPrimaryInk
                                    )
                                ) {
                                    Text("Reintentar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                else -> {
                    val data = state.overview!!

                    // 2x2 KPI Bento Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiTile(
                                    value = data.criticalCount.toString(),
                                    valueColor = FigmaCriticalAccent,
                                    label = "Vulnerabilidades Críticas",
                                    meta = if (data.criticalCount > 0) "↗ ${data.criticalCount.coerceAtMost(2)} hoy" else "Sin críticas",
                                    metaColor = FigmaCriticalAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiTile(
                                    value = data.pendingCount.toString(),
                                    valueColor = FigmaHighAccent,
                                    label = "Por Resolver",
                                    meta = "Pendientes",
                                    metaColor = FigmaInkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiTile(
                                    value = data.totalActiveCount.toString(),
                                    valueColor = FigmaPrimaryWhite,
                                    label = "Total activas",
                                    meta = "En ${data.systemsCount} sistemas",
                                    metaColor = FigmaInkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiTile(
                                    value = data.resolvedCount.toString(),
                                    valueColor = FigmaLowAccent,
                                    label = "Resueltas",
                                    meta = "Este mes",
                                    metaColor = FigmaInkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Analysis Card (Donut + Horizontal Severity Bars)
                    item {
                        AnalysisCard(data = data)
                    }

                    // Recent Findings Header
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Últimos hallazgos",
                                color = FigmaPrimaryWhite,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ver todos →",
                                color = FigmaInkMuted,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenReports)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    items(data.recentFindings.take(2), key = { it.id }) { finding ->
                        RecentFindingRow(
                            finding = finding,
                            onClick = { onOpenDetail(finding.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    value: String,
    valueColor: Color,
    label: String,
    meta: String,
    metaColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = FigmaCardSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    color = valueColor,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = meta,
                    color = metaColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                color = FigmaInkSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnalysisCard(data: DashboardOverview) {
    val total = (data.criticalCount + data.highCount + data.mediumCount + data.lowCount).coerceAtLeast(1)

    Surface(
        color = FigmaCardSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Análisis",
                    color = FigmaPrimaryWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = data.globalRiskLabel,
                    color = FigmaInkMuted,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 4-segment Donut Chart
                Box(
                    modifier = Modifier.size(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val segments = listOf(
                        data.criticalCount to FigmaCriticalAccent,
                        data.highCount to FigmaHighAccent,
                        data.mediumCount to FigmaMediumAccent,
                        data.lowCount to FigmaLowAccent
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 10.dp.toPx()
                        val pad = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val sum = segments.sumOf { it.first }.coerceAtLeast(1).toFloat()
                        var startAngle = -90f
                        segments.forEach { (count, color) ->
                            if (count > 0) {
                                val sweep = (count / sum) * 360f
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = data.totalActiveCount.toString(),
                            color = FigmaPrimaryWhite,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "activas",
                            color = FigmaInkMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                // 4 horizontal progress bars
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    SeverityBarRow("Crítica", data.criticalCount, total, FigmaCriticalAccent)
                    SeverityBarRow("Alta", data.highCount, total, FigmaHighAccent)
                    SeverityBarRow("Media", data.mediumCount, total, FigmaMediumAccent)
                    SeverityBarRow("Baja", data.lowCount, total, FigmaLowAccent)
                }
            }
        }
    }
}

@Composable
private fun SeverityBarRow(
    label: String,
    count: Int,
    total: Int,
    color: Color
) {
    val fraction = (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = FigmaInkSecondary, fontSize = 12.sp)
            Text(text = count.toString(), color = FigmaInkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF2B2D33))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(if (count > 0) 0.06f else 0f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun RecentFindingRow(
    finding: VulnerabilityEntity,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = FigmaCardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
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
                Text(
                    text = finding.cveId ?: finding.internalCode,
                    color = FigmaPrimaryWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = finding.title,
                    color = FigmaInkMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            FigmaSeverityBadge(severity = finding.severity, score = finding.cvssScore)
        }
    }
}
