package com.vulnfollowup.mobile.ui.assistant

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.ui.components.SparkleStarIcon
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaLowBg
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

/**
 * Screen 04 · AI Assistant — Exact defensive mitigation assistant matching `04-ai-assistant.png`.
 */
@Composable
fun AiAssistantScreen(
    session: UserSession?,
    viewModel: AiAssistantViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FigmaBackground)
            .padding(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding()
            )
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "AI Assistant",
                    color = FigmaPrimaryWhite,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                SparkleStarIcon(
                    tint = FigmaPrimaryWhite,
                    filled = false,
                    showMiniStar = true,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Asistente de mitigación",
                    color = FigmaInkMuted,
                    fontSize = 14.sp
                )
                if (state.messages.isNotEmpty()) {
                    Text(
                        text = "Nueva consulta",
                        color = FigmaInkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = viewModel::clearConversation)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Scrollable Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = Color(0xFF282A2F),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, FigmaSubtleBorder),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            SparkleStarIcon(
                                tint = FigmaPrimaryWhite,
                                showMiniStar = true,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "VulnFollowUp AI",
                        color = FigmaPrimaryWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "·  Ahora",
                        color = FigmaInkMuted,
                        fontSize = 12.sp
                    )
                }
            }

            item {
                Surface(
                    color = FigmaCardSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Tu siguiente paso, más claro.",
                            color = FigmaPrimaryWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hola, ${session?.shortRoleBadge ?: "Analista"}. Soy tu asistente de seguridad. Te ayudo a entender los hallazgos y a convertirlos en acciones.",
                            color = FigmaInkSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                        Text(
                            text = "¿Por dónde empezamos?",
                            color = FigmaPrimaryWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.messages.isEmpty()) {
                item {
                    Text(
                        text = "SUGERENCIAS PARA TI",
                        color = FigmaInkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(top = 12.dp, start = 2.dp)
                    )
                }

                item {
                    SuggestionPromptCard(
                        icon = Icons.Outlined.WarningAmber,
                        text = "Resumir vulnerabilidades críticas",
                        onClick = { viewModel.submitPrompt("Resumir vulnerabilidades críticas") }
                    )
                }
                item {
                    SuggestionPromptCard(
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        text = "Generar plan de mitigación",
                        onClick = { viewModel.submitPrompt("Generar plan de mitigación") }
                    )
                }
                item {
                    SuggestionPromptCard(
                        icon = Icons.Outlined.BarChart,
                        text = "Priorizar por impacto",
                        onClick = { viewModel.submitPrompt("Priorizar por impacto") }
                    )
                }
            } else {
                items(state.messages, key = { it.id }) { msg ->
                    ChatBubble(msg)
                }
                if (state.isThinking) {
                    item {
                        Surface(
                            color = FigmaCardSurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = FigmaLowAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Analizando vulnerabilidades con VulnFollowUp AI...",
                                    color = FigmaInkMuted,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }
        }

        // Bottom Disclaimer + Prompt Input matching 04-ai-assistant.png
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "La IA puede cometer errores. Verifica las recomendaciones.",
                color = FigmaInkMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
            Surface(
                color = Color(0xFF1A1B1F),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF33353D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.inputText.isEmpty()) {
                            Text(
                                text = "Pregunta sobre tus vulnerabilidades...",
                                color = FigmaInkMuted,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = state.inputText,
                            onValueChange = viewModel::onInputChanged,
                            singleLine = true,
                            textStyle = TextStyle(color = FigmaInkPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(FigmaPrimaryWhite),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { viewModel.submitPrompt() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = { viewModel.submitPrompt() },
                        enabled = !state.isThinking,
                        color = if (state.isThinking) Color(0xFF454852) else FigmaPrimaryWhite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowUpward,
                                contentDescription = "Enviar pregunta al asistente",
                                tint = FigmaPrimaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionPromptCard(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF1A1B1F),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF2D2F36)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FigmaInkSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                color = FigmaInkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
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
private fun ChatBubble(message: AssistantMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.fromUser) Color(0xFF2E3037) else FigmaCardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = if (message.fromUser) 0.12f else 0.06f)),
            modifier = Modifier.fillMaxWidth(if (message.fromUser) 0.85f else 0.96f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!message.fromUser && !message.sourceLabel.isNullOrBlank()) {
                    Surface(
                        color = if (message.isLiveBedrock) FigmaLowBg else Color(0xFF282A30),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = message.sourceLabel,
                            color = if (message.isLiveBedrock) FigmaLowAccent else FigmaInkMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = message.text,
                    color = FigmaInkPrimary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}
