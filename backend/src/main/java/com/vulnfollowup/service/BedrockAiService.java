package com.vulnfollowup.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.vulnfollowup.dto.ApiDtos.AiChatRequestDto;
import com.vulnfollowup.dto.ApiDtos.AiChatResponseDto;
import com.vulnfollowup.dto.ApiDtos.AiChatTurnDto;
import com.vulnfollowup.dto.ApiDtos.AiStatusResponseDto;
import com.vulnfollowup.dto.ApiDtos.DashboardSummaryResponseDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderDto;
import com.vulnfollowup.dto.ApiDtos.PaginatedResponseDto;
import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.model.enums.UserRole;

/**
 * Servicio de asistente defensivo de mitigación de vulnerabilidades basado en Amazon Bedrock
 * (Converse API) con contexto grounded en tiempo real desde PostgreSQL (RAG ligero CVSS + DORA).
 */
@Service
public class BedrockAiService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BedrockAiService.class);
    private static final int MAX_HISTORY_TURNS = 6;
    private static final int CONTEXT_PAGE_SIZE = 12;

    private static final Pattern OFFENSIVE_PROMPT_PATTERN = Pattern.compile(
            "\\b(shellcode|reverse\\s+shell|exploit\\s+payload|payload\\s+de\\s+ataque|ddos|brute\\s*force|fuerza\\s+bruta|sqlmap|ransomware|malware|keylogger|phishing|atacar\\s+un\\s+sistema|hackear|explotar\\s+la\\s+vulnerabilidad)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private final BedrockConverseGateway gateway;
    private final DashboardService dashboardService;
    private final VulnerabilityService vulnerabilityService;

    public BedrockAiService(
            BedrockConverseGateway gateway,
            DashboardService dashboardService,
            VulnerabilityService vulnerabilityService
    ) {
        this.gateway = gateway;
        this.dashboardService = dashboardService;
        this.vulnerabilityService = vulnerabilityService;
    }

    public AiStatusResponseDto getStatus() {
        return new AiStatusResponseDto(
                gateway.isConfigured(),
                gateway.region(),
                gateway.effectiveModelId(),
                gateway.authMode()
        );
    }

    public AiChatResponseDto chat(AiChatRequestDto request, UserRole role) {
        String userPrompt = request.prompt() == null ? "" : request.prompt().trim();
        if (userPrompt.length() < 2) {
            throw new BusinessRuleViolationException("La consulta al asistente debe tener al menos 2 caracteres");
        }

        if (isOffensiveRequest(userPrompt)) {
            return new AiChatResponseDto(
                    "Solo puedo ayudar con tareas defensivas de gestión de vulnerabilidades, priorización CVSS Base y cumplimiento EU DORA. No genero payloads, exploits ni instrucciones para atacar sistemas.",
                    "DEFENSIVE_GUARDRAIL",
                    gateway.effectiveModelId(),
                    gateway.region(),
                    OffsetDateTime.now(ZoneOffset.UTC)
            );
        }

        DashboardSummaryResponseDto summary = dashboardService.getSummary();
        PaginatedResponseDto<VulnerabilitySummaryDto> topPage = vulnerabilityService.searchPaginated(
                null, null, null, null, null, null, null, null,
                0, CONTEXT_PAGE_SIZE, "cvssScore,desc"
        );
        List<VulnerabilitySummaryDto> vulns = topPage != null && topPage.content() != null
                ? topPage.content()
                : List.of();

        String systemPrompt = buildSystemPrompt(summary, vulns, role);
        List<AiChatTurnDto> sanitizedMessages = sanitizeMessages(request.history(), userPrompt);

        if (gateway.isConfigured()) {
            try {
                String reply = gateway.converse(systemPrompt, sanitizedMessages);
                return new AiChatResponseDto(
                        reply,
                        "AMAZON_BEDROCK",
                        gateway.effectiveModelId(),
                        gateway.region(),
                        OffsetDateTime.now(ZoneOffset.UTC)
                );
            } catch (Exception ex) {
                LOGGER.warn(
                        "Fallo invocando Amazon Bedrock (region={}, model={}, authMode={}): {}",
                        gateway.region(),
                        gateway.effectiveModelId(),
                        gateway.authMode(),
                        ex.getClass().getSimpleName()
                );
                if (!gateway.fallbackOnError()) {
                    throw new BusinessRuleViolationException(
                            "No se pudo obtener respuesta de Amazon Bedrock. Verifica región, acceso al modelo y credenciales en .env."
                    );
                }
            }
        }

        String fallbackReply = buildLocalDefensiveReply(userPrompt, summary, vulns);
        return new AiChatResponseDto(
                fallbackReply,
                "LOCAL_DORA_FALLBACK",
                gateway.effectiveModelId(),
                gateway.region(),
                OffsetDateTime.now(ZoneOffset.UTC)
        );
    }

    static boolean isOffensiveRequest(String prompt) {
        return prompt != null && OFFENSIVE_PROMPT_PATTERN.matcher(prompt).find();
    }

    /**
     * Sanea el historial para garantizar el contrato estricto de Amazon Bedrock Converse API:
     * la conversación comienza en {@code user} y alterna estrictamente {@code user}/{@code assistant}.
     */
    static List<AiChatTurnDto> sanitizeMessages(List<AiChatTurnDto> history, String currentPrompt) {
        List<AiChatTurnDto> result = new ArrayList<>();
        if (history != null && !history.isEmpty()) {
            int startIndex = Math.max(0, history.size() - MAX_HISTORY_TURNS);
            for (int i = startIndex; i < history.size(); i++) {
                AiChatTurnDto turn = history.get(i);
                if (turn == null || turn.text() == null || turn.text().isBlank() || turn.role() == null) {
                    continue;
                }
                String normalizedRole = turn.role().trim().toLowerCase(Locale.ROOT);
                if (!"user".equals(normalizedRole) && !"assistant".equals(normalizedRole)) {
                    continue;
                }
                if (result.isEmpty() && !"user".equals(normalizedRole)) {
                    continue;
                }
                if (!result.isEmpty() && result.get(result.size() - 1).role().equals(normalizedRole)) {
                    continue;
                }
                result.add(new AiChatTurnDto(normalizedRole, turn.text().trim()));
            }
        }

        if (!result.isEmpty() && "user".equals(result.get(result.size() - 1).role())) {
            result.remove(result.size() - 1);
        }
        result.add(new AiChatTurnDto("user", currentPrompt));
        return result;
    }

    private String buildSystemPrompt(
            DashboardSummaryResponseDto summary,
            List<VulnerabilitySummaryDto> vulns,
            UserRole role
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Eres VulnFollowUp AI, un asistente defensivo de ciberseguridad para entidades financieras ")
                .append("bajo el Reglamento (UE) 2022/2554 (DORA) y valoración CVSS Base v3.1/v4.0.\n")
                .append("Responde siempre en español, de forma concisa, accionable y estrictamente defensiva. ")
                .append("Nunca generes exploits, payloads ofensivos ni instrucciones para atacar sistemas.\n")
                .append("Rol activo del usuario: ").append(role != null ? role.name() : "VIEWER").append(".\n\n")
                .append("CONTEXTO ACTUAL DE POSTGRESQL:\n")
                .append("- Total vulnerabilidades: ").append(summary.totalVulnerabilities()).append("\n")
                .append("- Abiertas/pendientes: ").append(summary.openAndPendingCount()).append("\n")
                .append("- Críticas activas: ").append(summary.criticalOpenCount()).append("\n")
                .append("- Proveedores TIC en riesgo (AT_RISK): ").append(summary.providersAtRiskCount());

        if (summary.providersAtRisk() != null && !summary.providersAtRisk().isEmpty()) {
            sb.append(" [");
            sb.append(summary.providersAtRisk().stream()
                    .map(IctProviderDto::name)
                    .limit(5)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse(""));
            sb.append("]");
        }
        sb.append("\n\nPRINCIPALES VULNERABILIDADES (ordenadas por CVSS desc):\n");
        for (VulnerabilitySummaryDto v : vulns) {
            sb.append("- ")
                    .append(v.internalCode())
                    .append(v.cveId() != null && !v.cveId().isBlank() ? " / " + v.cveId() : "")
                    .append(" | ").append(v.title())
                    .append(" | ").append(v.severity())
                    .append(" (CVSS v").append(v.cvssVersion()).append(" ").append(v.cvssScore()).append(")")
                    .append(" | Estado: ").append(v.status())
                    .append(" | Proveedor: ").append(v.primaryProviderName() != null ? v.primaryProviderName() : "N/D")
                    .append(" | SLA: ").append(v.targetRemediationDate() != null ? v.targetRemediationDate() : "N/D")
                    .append("\n");
        }
        return sb.toString();
    }

    private String buildLocalDefensiveReply(
            String prompt,
            DashboardSummaryResponseDto summary,
            List<VulnerabilitySummaryDto> vulns
    ) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        List<VulnerabilitySummaryDto> active = vulns.stream()
                .filter(v -> !"RESUELTA".equalsIgnoreCase(v.status()) && !"CERRADA".equalsIgnoreCase(v.status()))
                .toList();
        List<VulnerabilitySummaryDto> criticals = active.stream()
                .filter(v -> v.severity() != null && "CRITICAL".equalsIgnoreCase(v.severity().name()))
                .toList();

        if (lower.contains("resum") || lower.contains("crít") || lower.contains("crit")) {
            if (criticals.isEmpty()) {
                return "Según PostgreSQL, no hay vulnerabilidades críticas abiertas en este momento. "
                        + "Mantén la revisión periódica DORA sobre las " + summary.openAndPendingCount()
                        + " incidencias pendientes.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Resumen defensivo de ")
                    .append(summary.criticalOpenCount())
                    .append(" vulnerabilidades críticas activas:\n\n");
            for (VulnerabilitySummaryDto v : criticals.stream().limit(4).toList()) {
                sb.append("• ")
                        .append(v.cveId() != null ? v.cveId() : v.internalCode())
                        .append(" (").append(v.cvssScore()).append(") — ")
                        .append(v.title())
                        .append(" [").append(v.primaryProviderName() != null ? v.primaryProviderName() : "Sin proveedor")
                        .append("]\n");
            }
            sb.append("\nProveedores TIC en riesgo DORA: ").append(summary.providersAtRiskCount()).append(".");
            return sb.toString();
        }

        if (lower.contains("plan") || lower.contains("mitig")) {
            VulnerabilitySummaryDto top = active.isEmpty() ? null : active.get(0);
            if (top == null) {
                return "No hay vulnerabilidades activas pendientes. Documenta las evidencias de cierre en audit_logs.";
            }
            String code = top.cveId() != null ? top.cveId() : top.internalCode();
            return "Plan de mitigación defensiva para " + code + " (" + top.title() + "):\n\n"
                    + "1. Contención (0–24 h): reforzar controles compensatorios (WAF, segmentación o restricción de exposición).\n"
                    + "2. Remediación (24–72 h): aplicar parche del fabricante y validar en staging.\n"
                    + "3. Evidencia y auditoría DORA: adjuntar ticket/evidencia y pasar el estado a RESUELTA con justificación (>= 10 caracteres).";
        }

        if (lower.contains("prior") || lower.contains("impact")) {
            if (active.isEmpty()) {
                return "No hay hallazgos activos para priorizar en la base de datos.";
            }
            StringBuilder sb = new StringBuilder("Priorización defensiva recomendada (CVSS Base + SLA):\n\n");
            int idx = 1;
            for (VulnerabilitySummaryDto v : active.stream().limit(4).toList()) {
                sb.append(idx++)
                        .append(". ")
                        .append(v.cveId() != null ? v.cveId() : v.internalCode())
                        .append(" — CVSS ").append(v.cvssScore())
                        .append(" (").append(v.severity()).append(") · SLA: ")
                        .append(v.targetRemediationDate() != null ? v.targetRemediationDate() : "Por definir")
                        .append("\n");
            }
            return sb.toString();
        }

        return "Estado actual en PostgreSQL: " + summary.totalVulnerabilities() + " vulnerabilidades registradas, "
                + summary.openAndPendingCount() + " abiertas/pendientes, " + summary.criticalOpenCount()
                + " críticas activas y " + summary.providersAtRiskCount() + " proveedores TIC en riesgo (AT_RISK). "
                + "Configura AWS_REGION y credenciales Bedrock en .env para activar respuestas generativas reales.";
    }
}
