package com.vulnfollowup.mobile.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class MessageFilter(val label: String) {
    ALL("Todos"),
    UNREAD("Sin leer"),
    CLIENTS("Clientes"),
    TEAM("Equipo")
}

data class ThreadReply(
    val author: String,
    val text: String,
    val time: String,
    val isMine: Boolean
)

data class CveThread(
    val id: String,
    val initials: String,
    val contactName: String,
    val contactGroup: String,
    val isClient: Boolean,
    val cveTag: String,
    val severity: String,
    val vulnerabilityId: Int,
    val preview: String,
    val timeLabel: String,
    val unreadCount: Int,
    val replies: List<ThreadReply>
)

data class MessagesUiState(
    val filter: MessageFilter = MessageFilter.ALL,
    val threads: List<CveThread> = initialFigmaThreads(),
    val activeThreadId: String? = null,
    val showNewThreadSheet: Boolean = false
) {
    val totalUnread: Int get() = threads.sumOf { it.unreadCount }

    val filteredThreads: List<CveThread>
        get() = when (filter) {
            MessageFilter.ALL -> threads
            MessageFilter.UNREAD -> threads.filter { it.unreadCount > 0 }
            MessageFilter.CLIENTS -> threads.filter { it.isClient }
            MessageFilter.TEAM -> threads.filter { !it.isClient }
        }

    val activeThread: CveThread?
        get() = threads.firstOrNull { it.id == activeThreadId }
}

private fun initialFigmaThreads(): List<CveThread> = listOf(
    CveThread(
        id = "t1",
        initials = "CM",
        contactName = "Carlos Méndez",
        contactGroup = "Cliente",
        isClient = true,
        cveTag = "CVE-2026-1042 · Crítica",
        severity = "CRITICAL",
        vulnerabilityId = 1042,
        preview = "¿Se ha resuelto ya la inyección SQL en el portal? Necesitamos validar el parche hoy.",
        timeLabel = "10:24",
        unreadCount = 2,
        replies = listOf(
            ThreadReply(
                author = "Carlos Méndez",
                text = "¿Se ha resuelto ya la inyección SQL en el portal? Necesitamos validar el parche hoy.",
                time = "10:24",
                isMine = false
            )
        )
    ),
    CveThread(
        id = "t2",
        initials = "ES",
        contactName = "Elena Silva",
        contactGroup = "Equipo SOC",
        isClient = false,
        cveTag = "CVE-2026-0831 · Alta",
        severity = "HIGH",
        vulnerabilityId = 831,
        preview = "Hemos aplicado el fix del XSS en el panel admin. ¿Puedes confirmar la verificación?",
        timeLabel = "09:48",
        unreadCount = 1,
        replies = listOf(
            ThreadReply(
                author = "Elena Silva",
                text = "Hemos aplicado el fix del XSS en el panel admin. ¿Puedes confirmar la verificación?",
                time = "09:48",
                isMine = false
            )
        )
    ),
    CveThread(
        id = "t3",
        initials = "JR",
        contactName = "Javier Ruiz",
        contactGroup = "API Pagos",
        isClient = false,
        cveTag = "CVE-2026-0726 · Media",
        severity = "MEDIUM",
        vulnerabilityId = 726,
        preview = "Actualizamos TLS 1.3 en api-prod-02 según tu informe. Queda listo para cierre.",
        timeLabel = "Ayer",
        unreadCount = 0,
        replies = listOf(
            ThreadReply(
                author = "Javier Ruiz",
                text = "Actualizamos TLS 1.3 en api-prod-02 según tu informe. Queda listo para cierre.",
                time = "Ayer",
                isMine = false
            )
        )
    ),
    CveThread(
        id = "t4",
        initials = "LG",
        contactName = "Laura Gil",
        contactGroup = "Infraestructura",
        isClient = false,
        cveTag = "CVE-2026-0618 · Baja",
        severity = "LOW",
        vulnerabilityId = 618,
        preview = "Cabeceras del servidor ocultadas correctamente. Vulnerabilidad resuelta y cerrada.",
        timeLabel = "03 dic",
        unreadCount = 0,
        replies = listOf(
            ThreadReply(
                author = "Laura Gil",
                text = "Cabeceras del servidor ocultadas correctamente. Vulnerabilidad resuelta y cerrada.",
                time = "03 dic",
                isMine = false
            )
        )
    )
)

class MessagesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()

    fun selectFilter(filter: MessageFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun openThread(threadId: String) {
        _uiState.update { state ->
            state.copy(
                activeThreadId = threadId,
                threads = state.threads.map {
                    if (it.id == threadId) it.copy(unreadCount = 0) else it
                }
            )
        }
    }

    fun closeThread() {
        _uiState.update { it.copy(activeThreadId = null) }
    }

    fun sendReply(authorLabel: String, message: String) {
        val clean = message.trim()
        val id = _uiState.value.activeThreadId ?: return
        if (clean.isEmpty()) return

        _uiState.update { state ->
            state.copy(
                threads = state.threads.map { t ->
                    if (t.id == id) {
                        t.copy(
                            preview = clean,
                            timeLabel = "Ahora",
                            unreadCount = 0,
                            replies = t.replies + ThreadReply(
                                author = authorLabel,
                                text = clean,
                                time = "Ahora",
                                isMine = true
                            )
                        )
                    } else t
                }
            )
        }
    }

    fun setNewThreadSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showNewThreadSheet = visible) }
    }

    fun createThread(contactName: String, cveCode: String, body: String, severity: String) {
        val cleanContact = contactName.trim().ifBlank { "Equipo SOC" }
        val cleanCve = cveCode.trim().ifBlank { "CVE-2026-1042" }
        val cleanBody = body.trim().ifBlank { "Consulta de seguimiento sobre $cleanCve." }
        val initials = cleanContact.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifBlank { "VF" }
        val sevLabel = when (severity) {
            "CRITICAL" -> "Crítica"
            "HIGH" -> "Alta"
            "MEDIUM" -> "Media"
            else -> "Baja"
        }
        val newThread = CveThread(
            id = "t_${System.currentTimeMillis()}",
            initials = initials,
            contactName = cleanContact,
            contactGroup = "Cliente",
            isClient = true,
            cveTag = "$cleanCve · $sevLabel",
            severity = severity,
            vulnerabilityId = 1042,
            preview = cleanBody,
            timeLabel = "Ahora",
            unreadCount = 0,
            replies = listOf(
                ThreadReply(author = "Tú", text = cleanBody, time = "Ahora", isMine = true)
            )
        )
        _uiState.update { state ->
            state.copy(
                threads = listOf(newThread) + state.threads,
                showNewThreadSheet = false
            )
        }
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MessagesViewModel() as T
            }
        }
    }
}
