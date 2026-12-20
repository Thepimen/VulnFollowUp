package com.vulnfollowup.mobile.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.remote.AiChatTurnDto
import com.vulnfollowup.mobile.data.repository.VulnRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class AssistantMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val timestampLabel: String = "Ahora",
    val sourceLabel: String? = null,
    val isLiveBedrock: Boolean = false
)

data class AiAssistantUiState(
    val inputText: String = "",
    val messages: List<AssistantMessage> = emptyList(),
    val cachedVulns: List<VulnerabilityEntity> = emptyList(),
    val isThinking: Boolean = false
)

class AiAssistantViewModel(
    private val repository: VulnRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiAssistantUiState())
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = repository.loadVulnerabilities(null, null, null).getOrNull()?.items.orEmpty()
            _uiState.update { it.copy(cachedVulns = loaded) }
        }
    }

    fun onInputChanged(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun submitPrompt(rawPrompt: String? = null) {
        if (_uiState.value.isThinking) return
        val text = (rawPrompt ?: _uiState.value.inputText).trim()
        if (text.isBlank()) return

        val priorHistory = _uiState.value.messages
            .takeLast(6)
            .map { msg ->
                AiChatTurnDto(
                    role = if (msg.fromUser) "user" else "assistant",
                    text = msg.text.take(1800)
                )
            }

        val userMsg = AssistantMessage(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = text
        )

        _uiState.update { state ->
            state.copy(
                inputText = if (rawPrompt == null) "" else state.inputText,
                messages = state.messages + userMsg,
                isThinking = true
            )
        }

        viewModelScope.launch {
            val remoteResult = repository.askAiAssistant(prompt = text, history = priorHistory)
            val botMsg = remoteResult.fold(
                onSuccess = { res ->
                    val isBedrock = res.provider == "AMAZON_BEDROCK"
                    val label = when {
                        isBedrock -> "Amazon Bedrock · ${shortModelName(res.modelId)}"
                        res.provider == "DEFENSIVE_GUARDRAIL" -> "Guardrail defensivo"
                        else -> "Servidor DORA · Modo local"
                    }
                    AssistantMessage(
                        id = "a_${System.currentTimeMillis()}",
                        fromUser = false,
                        text = res.reply,
                        sourceLabel = label,
                        isLiveBedrock = isBedrock
                    )
                },
                onFailure = {
                    val offlineReply = buildDefensiveReply(text, _uiState.value.cachedVulns)
                    AssistantMessage(
                        id = "a_${System.currentTimeMillis()}",
                        fromUser = false,
                        text = offlineReply,
                        sourceLabel = "Modo Offline · Caché Room",
                        isLiveBedrock = false
                    )
                }
            )
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + botMsg,
                    isThinking = false
                )
            }
        }
    }

    fun clearConversation() {
        _uiState.update { it.copy(messages = emptyList(), isThinking = false) }
    }

    private fun shortModelName(modelId: String?): String {
        if (modelId.isNullOrBlank()) return "Converse"
        val clean = modelId.lowercase(Locale.ROOT)
        return when {
            clean.contains("nova-lite") -> "Nova Lite"
            clean.contains("nova-micro") -> "Nova Micro"
            clean.contains("nova-pro") -> "Nova Pro"
            clean.contains("claude-3-5-haiku") -> "Claude 3.5 Haiku"
            clean.contains("claude-3-5-sonnet") -> "Claude 3.5 Sonnet"
            else -> modelId.substringAfterLast(".").substringBefore(":")
        }
    }

    private fun buildDefensiveReply(
        prompt: String,
        vulns: List<VulnerabilityEntity>
    ): String {
        val lower = prompt.lowercase(Locale.ROOT)
        val active = vulns.filter { it.status != "RESUELTA" && it.status != "CERRADA" }
            .sortedByDescending { it.cvssScore }
        val criticals = active.filter { it.severity == "CRITICAL" }
        val highs = active.filter { it.severity == "HIGH" }

        return when {
            lower.contains("resum") || lower.contains("crít") || lower.contains("crit") -> {
                if (criticals.isEmpty()) {
                    "No se detectan vulnerabilidades críticas abiertas en la caché actual. Mantén la revisión periódica DORA y verifica los hallazgos de severidad Alta (${highs.size})."
                } else {
                    val bullets = criticals.take(4).joinToString("\n") { v ->
                        val code = v.cveId ?: v.internalCode
                        "• $code (${String.format(Locale.US, "%.1f", v.cvssScore)}) — ${v.title} [${v.primaryProviderName ?: "Sin proveedor"}]"
                    }
                    "Tienes ${criticals.size} vulnerabilidades críticas activas que requieren actuación inmediata:\n\n$bullets\n\nRecomendación defensiva: prioriza primero aquellas expuestas a Internet o ligadas a proveedores TIC críticos bajo DORA."
                }
            }

            lower.contains("plan") || lower.contains("mitig") -> {
                val top = active.firstOrNull()
                if (top == null) {
                    "Actualmente no hay vulnerabilidades activas pendientes. Te recomiendo documentar evidencias de cierre en audit_logs."
                } else {
                    val code = top.cveId ?: top.internalCode
                    val step = top.remediationPlan
                        ?: "Aplicar parche oficial del fabricante, validar en staging y registrar evidencia de cierre."
                    "Plan de mitigación defensiva propuesto para $code (${top.title}):\n\n" +
                        "1. Contención (0–24h): activar controles compensatorios (WAF, restricción de acceso o desactivación de servicio expuesto).\n" +
                        "2. Remediación (24–72h): $step\n" +
                        "3. Verificación: confirmar el parche en preproducción y adjuntar ticket/URL en comentarios.\n" +
                        "4. Auditoría DORA: actualizar el estado a RESUELTA con justificación (>= 10 caracteres)."
                }
            }

            lower.contains("prior") || lower.contains("impact") -> {
                if (active.isEmpty()) {
                    "No hay hallazgos activos para priorizar."
                } else {
                    val ranked = active.take(4).mapIndexed { index, v ->
                        val code = v.cveId ?: v.internalCode
                        "${index + 1}. $code — CVSS ${String.format(Locale.US, "%.1f", v.cvssScore)} (${v.severity}) · SLA: ${v.targetRemediationDate ?: "Por definir"}"
                    }.joinToString("\n")
                    "Orden recomendado por impacto técnico CVSS y prioridad operativa:\n\n$ranked\n\nNota: la severidad técnica CVSS se complementa con criticidad del activo y exposición del proveedor TIC."
                }
            }

            else -> {
                val count = active.size
                "Según los $count hallazgos activos sincronizados (${criticals.size} críticas, ${highs.size} altas):\n\n" +
                    "• Prioriza primero los registros con puntuación CVSS ≥ 9.0.\n" +
                    "• Comprueba si algún proveedor TIC crítico (ej. HostingSur S.L.) queda marcado en estado AT_RISK.\n" +
                    "• Puedes pedirme «Resumir vulnerabilidades críticas», «Generar plan de mitigación» o «Priorizar por impacto»."
            }
        }
    }

    companion object {
        fun factory(repository: VulnRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AiAssistantViewModel(repository) as T
                }
            }
    }
}
