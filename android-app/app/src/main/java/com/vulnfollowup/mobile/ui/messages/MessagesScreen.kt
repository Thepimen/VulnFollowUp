package com.vulnfollowup.mobile.ui.messages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.ui.components.severityAccentColor
import com.vulnfollowup.mobile.ui.components.severityBadgeBg
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.theme.FigmaCardSurface
import com.vulnfollowup.mobile.ui.theme.FigmaInkMuted
import com.vulnfollowup.mobile.ui.theme.FigmaInkPrimary
import com.vulnfollowup.mobile.ui.theme.FigmaInkSecondary
import com.vulnfollowup.mobile.ui.theme.FigmaLowAccent
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryInk
import com.vulnfollowup.mobile.ui.theme.FigmaPrimaryWhite
import com.vulnfollowup.mobile.ui.theme.FigmaSubtleBorder

/**
 * Screen 07 · Mensajes — Exact client-team CVE messaging matching `07-mensajes.png`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    session: UserSession?,
    viewModel: MessagesViewModel,
    onOpenVulnerability: (Int) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FigmaBackground)
            .padding(top = contentPadding.calculateTopPadding() + 12.dp)
    ) {
        // Header: "Mensajes" + white "+ Nuevo" pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mensajes",
                color = FigmaPrimaryWhite,
                fontSize = 31.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )
            Surface(
                onClick = { viewModel.setNewThreadSheetVisible(true) },
                shape = RoundedCornerShape(999.dp),
                color = FigmaPrimaryWhite
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = FigmaPrimaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Nuevo",
                        color = FigmaPrimaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Subtitle + unread counter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.threads.size} conversaciones activas",
                color = FigmaInkMuted,
                fontSize = 13.sp
            )
            Text(
                text = "${state.totalUnread} sin leer",
                color = FigmaLowAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MessageFilter.entries.forEach { chip ->
                val selected = state.filter == chip
                Surface(
                    onClick = { viewModel.selectFilter(chip) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) FigmaPrimaryWhite else Color(0xFF1F2024),
                    border = if (selected) null else BorderStroke(1.dp, Color(0xFF33353C))
                ) {
                    Text(
                        text = chip.label,
                        color = if (selected) FigmaPrimaryInk else FigmaInkSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.filteredThreads, key = { it.id }) { thread ->
                MessageThreadCard(
                    thread = thread,
                    onClick = { viewModel.openThread(thread.id) }
                )
            }
        }
    }

    // Thread Conversation Sheet
    val active = state.activeThread
    if (active != null) {
        var draft by remember(active.id) { mutableStateOf("") }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::closeThread,
            sheetState = sheetState,
            containerColor = FigmaCardSurface,
            contentColor = FigmaInkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${active.contactName} · ${active.contactGroup}",
                            color = FigmaPrimaryWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = severityBadgeBg(active.severity),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = active.cveTag,
                                color = severityAccentColor(active.severity),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    TextButton(onClick = {
                        viewModel.closeThread()
                        onOpenVulnerability(active.vulnerabilityId)
                    }) {
                        Text("Ver CVE", color = FigmaLowAccent, fontSize = 12.sp)
                    }
                }

                active.replies.forEach { reply ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (reply.isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (reply.isMine) Color(0xFF2F323A) else Color(0xFF25262C),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${reply.author} · ${reply.time}",
                                    color = FigmaInkMuted,
                                    fontSize = 10.sp
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = reply.text,
                                    color = FigmaInkPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        placeholder = { Text("Responder mensaje...", color = FigmaInkMuted, fontSize = 13.sp) },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FigmaSubtleBorder,
                            unfocusedBorderColor = Color(0xFF2D2F36),
                            focusedTextColor = FigmaInkPrimary,
                            unfocusedTextColor = FigmaInkPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            viewModel.sendReply(session?.displayFullName ?: "Tú", draft)
                            draft = ""
                        },
                        color = FigmaPrimaryWhite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowUpward,
                                contentDescription = "Enviar respuesta",
                                tint = FigmaPrimaryInk
                            )
                        }
                    }
                }
            }
        }
    }

    // New Thread Sheet
    if (state.showNewThreadSheet) {
        var contact by remember { mutableStateOf("") }
        var cve by remember { mutableStateOf("CVE-2026-1042") }
        var body by remember { mutableStateOf("") }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setNewThreadSheetVisible(false) },
            sheetState = sheetState,
            containerColor = FigmaCardSurface,
            contentColor = FigmaInkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Nueva conversación", color = FigmaPrimaryWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("Destinatario", color = FigmaInkMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cve,
                    onValueChange = { cve = it },
                    label = { Text("CVE asociado", color = FigmaInkMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Mensaje", color = FigmaInkMuted) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { viewModel.createThread(contact, cve, body, "HIGH") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FigmaPrimaryWhite,
                        contentColor = FigmaPrimaryInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Iniciar conversación", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MessageThreadCard(
    thread: CveThread,
    onClick: () -> Unit
) {
    val badgeBg = severityBadgeBg(thread.severity)
    val badgeInk = severityAccentColor(thread.severity)

    Surface(
        onClick = onClick,
        color = FigmaCardSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Tinted initials circle
            Surface(
                color = badgeBg,
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = thread.initials,
                        color = badgeInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${thread.contactName} · ${thread.contactGroup}",
                        color = FigmaPrimaryWhite,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = thread.timeLabel,
                        color = if (thread.unreadCount > 0) FigmaLowAccent else FigmaInkMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = thread.cveTag,
                            color = badgeInk,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (thread.unreadCount > 0) {
                        Surface(
                            color = FigmaLowAccent,
                            shape = CircleShape,
                            modifier = Modifier.size(20.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = thread.unreadCount.toString(),
                                    color = FigmaPrimaryInk,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = thread.preview,
                    color = FigmaInkSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
