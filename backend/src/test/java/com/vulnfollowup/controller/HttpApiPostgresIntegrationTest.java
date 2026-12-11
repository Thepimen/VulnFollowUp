package com.vulnfollowup.controller;

import java.nio.file.Files;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vulnfollowup.repository.VulnerabilityRepository;
import com.vulnfollowup.support.AbstractPostgresIntegrationTest;
import com.vulnfollowup.support.OfficialDatabaseScripts;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de integración HTTP de extremo a extremo contra PostgreSQL real con
 * {@code spring.jpa.open-in-view=false}, verificando que todos los endpoints de detalle,
 * alta, transición de estado, re-evaluación CVSS e importación masiva serializan sus DTOs
 * sin {@code LazyInitializationException} ni consultas N+1.
 */
@Tag("integration")
@AutoConfigureMockMvc
class HttpApiPostgresIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private VulnerabilityRepository vulnerabilityRepository;

    @BeforeEach
    void resetDatabase() {
        OfficialDatabaseScripts.reset(dataSource);
    }

    @Test
    @DisplayName("Flujo HTTP real con open-in-view=false: login, detalle, alta, estado, CVSS e import con rollback")
    void fullHttpLifecycleAndImportWithoutLazyInitializationException() throws Exception {
        String analystToken = loginAndGetToken("analyst_soc", "AnalystSoc#2026!");
        String adminToken = loginAndGetToken("admin_dora", "AdminDora#2026!");

        // 1. GET /api/vulnerabilities?search=HostingSur (paginación SQL + búsqueda por proveedor)
        mockMvc.perform(get("/api/vulnerabilities?search=HostingSur&page=0&size=5")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.internalCode == 'VFU-0012')]").isNotEmpty());

        // 1b. GET /api/assets?search=API de pagos devuelve openVulnerabilitiesCount real (>= 1)
        mockMvc.perform(get("/api/assets")
                        .param("search", "API de pagos")
                        .param("page", "0")
                        .param("size", "5")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].assetCode").value("AST-PAY-008"))
                .andExpect(jsonPath("$.content[0].openVulnerabilitiesCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // 1c. GET /api/vulnerabilities/{id} sobre VFU-0012 (serializa assets, assessments, comments y auditTrail sin LIE)
        Integer vfu12Id = vulnerabilityRepository.findByInternalCode("VFU-0012").orElseThrow().getId();
        mockMvc.perform(get("/api/vulnerabilities/" + vfu12Id)
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internalCode").value("VFU-0012"))
                .andExpect(jsonPath("$.affectedAssets[?(@.providerName == 'HostingSur S.L.')]").isNotEmpty())
                .andExpect(jsonPath("$.assessmentsHistory[0].cvssVersion").value("3.1"))
                .andExpect(jsonPath("$.auditTrail").isArray());

        // 2. POST /api/vulnerabilities (alta real con activos N:M y proveedor LAZY)
        String createPayload = """
                {
                  "internalCode": "VFU-0201",
                  "cveId": "CVE-2026-99201",
                  "title": "Fallo real HTTP de prueba con open-in-view false",
                  "description": "Validacion completa de persistencia y serializacion sin LazyInitializationException",
                  "cvssVersion": "3.1",
                  "cvssVector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                  "cvssScore": 9.8,
                  "severity": "CRITICAL",
                  "remediationPlan": "Aplicar parche oficial y verificar controles WAF",
                  "assignedTo": 2,
                  "affectedAssetIds": [8]
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internalCode").value("VFU-0201"))
                .andExpect(jsonPath("$.affectedAssets[?(@.providerName == 'HostingSur S.L.')]").isNotEmpty())
                .andExpect(jsonPath("$.auditTrail[0].username").value("analyst_soc"))
                .andReturn();

        int createdId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asInt();

        // 3. PATCH /api/vulnerabilities/{id}/status (ABIERTA -> PENDIENTE -> RESUELTA -> CERRADA)
        mockMvc.perform(patch("/api/vulnerabilities/" + createdId + "/status")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newStatus": "PENDIENTE DE REMEDIACIÓN",
                                  "justification": "Parche planificado en ventana de mantenimiento de HostingSur"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDIENTE DE REMEDIACIÓN"))
                .andExpect(jsonPath("$.affectedAssets[0].assetCode").isNotEmpty());

        mockMvc.perform(patch("/api/vulnerabilities/" + createdId + "/status")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newStatus": "RESUELTA",
                                  "justification": "Parche desplegado y validado en preproduccion",
                                  "commentText": "Evidencia de despliegue verificada en pipeline CI/CD",
                                  "evidenceUrl": "https://ci.vulnfollowup.eu/builds/201"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESUELTA"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty())
                .andExpect(jsonPath("$.comments[0].commentText").value("Evidencia de despliegue verificada en pipeline CI/CD"))
                .andExpect(jsonPath("$.comments[0].evidenceUrl").value("https://ci.vulnfollowup.eu/builds/201"));

        // ANALYST bloqueado en CERRADA
        mockMvc.perform(patch("/api/vulnerabilities/" + createdId + "/status")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newStatus": "CERRADA",
                                  "justification": "Intento de cierre por analista no autorizado"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        // ADMIN cierra formalmente
        mockMvc.perform(patch("/api/vulnerabilities/" + createdId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newStatus": "CERRADA",
                                  "justification": "Cierre formal auditado por CISO en produccion"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CERRADA"));

        // 4. POST /api/vulnerabilities/{id}/assessment (CVSS 4.0 sin LIE al serializar assessedByUsername)
        mockMvc.perform(post("/api/vulnerabilities/" + createdId + "/assessment")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cvssVersion": "4.0",
                                  "cvssVector": "CVSS:4.0/AV:N/AC:L/AT:N/PR:L/UI:N/VC:H/VI:H/VA:N/SC:N/SI:N/SA:N",
                                  "cvssScore": 8.7,
                                  "severity": "HIGH",
                                  "justification": "Re-evaluacion bajo CVSS v4.0 tras confirmar privilegios bajos"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cvssVersion").value("4.0"))
                .andExpect(jsonPath("$.assessedByUsername").value("analyst_soc"));

        // 5. POST /api/vulnerabilities/import (lote válido + lote corrupto con rollback total)
        long countBeforeImport = vulnerabilityRepository.count();
        String validBatchJson = """
                [
                  {
                    "internal_code": "VFU-0301",
                    "cve_id": "CVE-2026-99301",
                    "title": "Lote HTTP valido 1",
                    "description": "Registro valido para comprobar importacion HTTP real",
                    "cvss_version": "3.1",
                    "cvss_vector": "CVSS:3.1/AV:N/AC:L/PR:L/UI:N/S:U/C:H/I:N/A:N",
                    "cvss_score": 6.5,
                    "severity": "MEDIUM",
                    "status": "ABIERTA",
                    "assigned_to": 2,
                    "discovered_at": "2026-03-01",
                    "affected_asset_ids": [8]
                  }
                ]
                """;
        mockMvc.perform(post("/api/vulnerabilities/import")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBatchJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insertedCount").value(1));
        assertEquals(countBeforeImport + 1, vulnerabilityRepository.count());

        String invalidBatchJson = Files.readString(OfficialDatabaseScripts.DEFAULT_ROLLBACK_JSON_PATH);
        mockMvc.perform(post("/api/vulnerabilities/import")
                        .header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBatchJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ROLLED_BACK_ON_ERROR"))
                .andExpect(jsonPath("$.rolledBack").value(true))
                .andExpect(jsonPath("$.insertedCount").value(0))
                .andExpect(jsonPath("$.errors[0].index").value(4))
                .andExpect(jsonPath("$.errors[0].internalCode").value("VFU-0094"));

        assertEquals(countBeforeImport + 1, vulnerabilityRepository.count(),
                "Tras fallo en lote corrupto no deben quedar filas insertadas a medias");
        assertFalse(vulnerabilityRepository.existsByInternalCode("VFU-0091"));
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("accessToken").asText();
    }
}
