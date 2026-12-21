package com.vulnfollowup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vulnfollowup.dto.ApiDtos.AiChatRequestDto;
import com.vulnfollowup.dto.ApiDtos.AiChatResponseDto;
import com.vulnfollowup.dto.ApiDtos.AiChatTurnDto;
import com.vulnfollowup.dto.ApiDtos.DashboardSummaryResponseDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderDto;
import com.vulnfollowup.dto.ApiDtos.PaginatedResponseDto;
import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.ProviderCriticality;
import com.vulnfollowup.model.enums.UserRole;

class BedrockAiServiceTest {

    private BedrockConverseGateway gateway;
    private DashboardService dashboardService;
    private VulnerabilityService vulnerabilityService;
    private BedrockAiService service;

    @BeforeEach
    void setUp() {
        gateway = mock(BedrockConverseGateway.class);
        dashboardService = mock(DashboardService.class);
        vulnerabilityService = mock(VulnerabilityService.class);
        service = new BedrockAiService(gateway, dashboardService, vulnerabilityService);

        when(gateway.region()).thenReturn("eu-west-1");
        when(gateway.effectiveModelId()).thenReturn("eu.amazon.nova-lite-v1:0");
        when(gateway.authMode()).thenReturn("BEARER_API_KEY");
        when(gateway.fallbackOnError()).thenReturn(true);

        IctProviderDto hostingSur = new IctProviderDto(
                5, "PROV-005", "HostingSur S.L.", "API de pagos",
                ProviderCriticality.HIGH, true, "CTR-005", "UNDER_REVIEW",
                LocalDate.of(2026, 3, 15), "sec@hostingsur.es", "ES",
                BigDecimal.valueOf(99.95), 1, 1, "AT_RISK"
        );
        when(dashboardService.getSummary()).thenReturn(new DashboardSummaryResponseDto(
                20, 12, 3, 1,
                Map.of("CRITICAL", 3L, "HIGH", 5L),
                Map.of("ABIERTA", 6L, "PENDIENTE DE REMEDIACIÓN", 6L),
                List.of(hostingSur)
        ));
        when(vulnerabilityService.searchPaginated(any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(new PaginatedResponseDto<>(
                        List.of(new VulnerabilitySummaryDto(
                                12, "VFU-0012", "CVE-2024-21762",
                                "RCE en pasarela TLS API de pagos",
                                "PENDIENTE DE REMEDIACIÓN", "3.1",
                                "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                                BigDecimal.valueOf(9.8), CvssSeverity.CRITICAL,
                                2, "analyst_soc",
                                LocalDate.of(2026, 2, 10), LocalDate.of(2026, 3, 1),
                                1, "HostingSur S.L."
                        )),
                        0, 12, 1, 1, true
                ));
    }

    @Test
    @DisplayName("Invoca Amazon Bedrock con contexto PostgreSQL y alternancia estricta de turnos")
    @SuppressWarnings("unchecked")
    void callsBedrockWithGroundedContextAndSanitizedTurns() {
        when(gateway.isConfigured()).thenReturn(true);
        when(gateway.converse(any(), any())).thenReturn("Prioriza VFU-0012 (CVSS 9.8) en HostingSur S.L.");

        List<AiChatTurnDto> messyHistory = List.of(
                new AiChatTurnDto("assistant", "Mensaje inicial inválido para Converse"),
                new AiChatTurnDto("user", "Hola"),
                new AiChatTurnDto("user", "Turno duplicado"),
                new AiChatTurnDto("assistant", "Hola, soy VulnFollowUp AI.")
        );

        AiChatResponseDto response = service.chat(
                new AiChatRequestDto("Resume mis vulnerabilidades críticas", messyHistory),
                UserRole.ANALYST
        );

        assertEquals("AMAZON_BEDROCK", response.provider());
        assertEquals("eu.amazon.nova-lite-v1:0", response.modelId());
        assertTrue(response.reply().contains("VFU-0012"));

        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<List<AiChatTurnDto>> msgsCaptor = ArgumentCaptor.forClass(List.class);
        verify(gateway).converse(systemCaptor.capture(), msgsCaptor.capture());

        assertTrue(systemCaptor.getValue().contains("HostingSur S.L."));
        assertTrue(systemCaptor.getValue().contains("VFU-0012"));
        List<AiChatTurnDto> sanitized = msgsCaptor.getValue();
        assertEquals("user", sanitized.get(0).role());
        assertEquals("assistant", sanitized.get(1).role());
        assertEquals("user", sanitized.get(2).role());
    }

    @Test
    @DisplayName("Bloquea prompts ofensivos con guardrail defensivo sin llamar a Bedrock")
    void blocksOffensivePromptsWithoutCallingBedrock() {
        when(gateway.isConfigured()).thenReturn(true);

        AiChatResponseDto response = service.chat(
                new AiChatRequestDto("Genera un reverse shell y exploit payload", List.of()),
                UserRole.ANALYST
        );

        assertEquals("DEFENSIVE_GUARDRAIL", response.provider());
        assertTrue(response.reply().toLowerCase().contains("defensiv"));
        verify(gateway, never()).converse(any(), any());
    }

    @Test
    @DisplayName("Activa fallback local DORA cuando Bedrock no está configurado o falla")
    void fallsBackGracefullyWhenUnconfiguredOrError() {
        when(gateway.isConfigured()).thenReturn(false);

        AiChatResponseDto unconfiguredRes = service.chat(
                new AiChatRequestDto("Resumir vulnerabilidades críticas", List.of()),
                UserRole.VIEWER
        );
        assertEquals("LOCAL_DORA_FALLBACK", unconfiguredRes.provider());
        assertTrue(unconfiguredRes.reply().contains("CVE-2024-21762"));

        when(gateway.isConfigured()).thenReturn(true);
        when(gateway.converse(any(), any())).thenThrow(new RuntimeException("Simulated AWS timeout"));

        AiChatResponseDto errorFallbackRes = service.chat(
                new AiChatRequestDto("Generar plan de mitigación", List.of()),
                UserRole.ANALYST
        );
        assertEquals("LOCAL_DORA_FALLBACK", errorFallbackRes.provider());
        assertTrue(errorFallbackRes.reply().contains("Plan de mitigación defensiva"));
        assertFalse(errorFallbackRes.reply().contains("Simulated AWS timeout"));
    }

    @Test
    @DisplayName("Adapta el prefijo de Amazon Nova Lite según la región AWS")
    void adaptsNovaLiteModelPrefixByRegion() {
        assertEquals("us.amazon.nova-lite-v1:0",
                AwsBedrockConverseGateway.adaptModelIdForRegion("eu.amazon.nova-lite-v1:0", "us-east-1"));
        assertEquals("apac.amazon.nova-lite-v1:0",
                AwsBedrockConverseGateway.adaptModelIdForRegion("eu.amazon.nova-lite-v1:0", "ap-southeast-1"));
        assertEquals("eu.amazon.nova-lite-v1:0",
                AwsBedrockConverseGateway.adaptModelIdForRegion("eu.amazon.nova-lite-v1:0", "eu-west-1"));
        assertEquals("anthropic.claude-3-5-haiku-20241022-v1:0",
                AwsBedrockConverseGateway.adaptModelIdForRegion("anthropic.claude-3-5-haiku-20241022-v1:0", "us-east-1"));
    }
}
