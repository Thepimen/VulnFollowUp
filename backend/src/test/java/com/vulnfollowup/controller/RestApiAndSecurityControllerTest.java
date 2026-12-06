package com.vulnfollowup.controller;

import com.vulnfollowup.config.*;
import com.vulnfollowup.dto.*;
import com.vulnfollowup.exception.*;
import com.vulnfollowup.model.*;
import com.vulnfollowup.model.enums.*;
import com.vulnfollowup.repository.*;
import com.vulnfollowup.security.*;
import com.vulnfollowup.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        AuthController.class,
        VulnerabilityController.class,
        AssetController.class,
        ProviderController.class,
        DashboardController.class,
        ReportController.class
})
@Import({
        SecurityConfig.class,
        SecurityCryptoConfig.class,
        JwtTokenService.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class,
        PspConcurrencyAndProcessService.class,
        AssetService.class,
        ProviderService.class,
        DashboardService.class
})
class RestApiAndSecurityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtService;

    @MockBean private AuthService authService;
    @MockBean private VulnerabilityService vulnService;
    @MockBean private VulnerabilityRepository vulnRepo;
    @MockBean private VulnerabilityAssetRepository vulnAssetRepo;
    @MockBean private RemediationCommentRepository commentRepo;
    @MockBean private UserRepository userRepo;
    @MockBean private AssetRepository assetRepo;
    @MockBean private TicProviderRepository provRepo;
    @MockBean private ProviderRiskJdbcDao provDao;
    @MockBean private CvssAssessmentRepository assessmentRepo;
    @MockBean private AuditLogRepository auditRepo;

    private User adminUser;
    private User analystUser;
    private User viewerUser;

    @BeforeEach
    void initUsers() {
        adminUser = new User("admin_dora", "ciso@vfu.eu", "Elena Vazquez", "$2b$12$hash", UserRole.ADMIN);
        adminUser.setId(1);
        analystUser = new User("analyst_soc", "carlos@vfu.eu", "Carlos Mendez", "$2b$12$hash", UserRole.ANALYST);
        analystUser.setId(2);
        viewerUser = new User("auditor_viewer", "javier@vfu.eu", "Javier Ortega", "$2b$12$hash", UserRole.VIEWER);
        viewerUser.setId(4);

        when(userRepo.findByUsername("admin_dora")).thenReturn(Optional.of(adminUser));
        when(userRepo.findByUsername("analyst_soc")).thenReturn(Optional.of(analystUser));
        when(userRepo.findByUsername("auditor_viewer")).thenReturn(Optional.of(viewerUser));
    }

    @Test
    @DisplayName("Login devuelve JWT valido y rechaza credenciales erroneas con 401")
    void loginSuccessAndFailure() throws Exception {
        when(authService.login("admin_dora", "AdminDora#2026!"))
                .thenReturn(new AuthResponse(1, "admin_dora", UserRole.ADMIN, true));
        when(authService.login("admin_dora", "wrong"))
                .thenThrow(new IllegalArgumentException(AuthService.INVALID_CREDENTIALS));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin_dora\",\"password\":\"AdminDora#2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin_dora\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Peticiones sin token o con JWT alg=none/manipulado devuelven 401")
    void rejectsMissingOrInvalidJwt() throws Exception {
        mockMvc.perform(get("/api/vulnerabilities"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        String algNoneHeader = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"admin_dora\",\"role\":\"ADMIN\",\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        String forgedToken = algNoneHeader + "." + payload + ".";

        mockMvc.perform(get("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + forgedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        String realToken = jwtService.generateToken(adminUser);
        String tamperedToken = realToken.substring(0, realToken.length() - 4) + "AAAA";
        mockMvc.perform(get("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("RBAC: VIEWER solo lectura, ANALYST bloqueado en CERRADA/providers, ADMIN autorizado")
    void rbacMatrixEnforcement() throws Exception {
        String viewerJwt = jwtService.generateToken(viewerUser);
        String analystJwt = jwtService.generateToken(analystUser);
        String adminJwt = jwtService.generateToken(adminUser);

        Vulnerability sample = new Vulnerability();
        sample.setId(12);
        sample.setInternalCode("VFU-0012");
        sample.setTitle("RCE en pasarela de pagos");
        sample.setDescription("Descripcion tecnica");
        sample.setStatus(VulnerabilityStatus.PENDIENTE_DE_REMEDIACION);
        sample.applyCvssSnapshot(CvssVersion.V3_1, "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                new BigDecimal("9.8"), CvssSeverity.CRITICAL);

        TicProvider hostingSur = new TicProvider("PROV-005", "HostingSur S.L.", "Pasarela pagos",
                ProviderCriticality.HIGH, "CTR-HS-05", LocalDate.of(2026, 3, 15), "sec@hostingsur.es");
        hostingSur.setId(5);

        ApiDtos.VulnerabilitySummaryDto sampleSummary = VulnerabilityService.toSummaryDto(sample);
        when(vulnService.searchPaginated(any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), anyString()))
                .thenReturn(new ApiDtos.PaginatedResponseDto<>(List.of(sampleSummary), 0, 10, 1L, 1, true));
        when(vulnService.findForExport(any(), any(), any())).thenReturn(List.of(sampleSummary));
        when(provRepo.findById(5)).thenReturn(Optional.of(hostingSur));
        when(provDao.findProviderRiskReportById(5)).thenReturn(Optional.of(
                new ProviderDoraRiskReportDto(5, "PROV-005", "HostingSur S.L.", "HIGH", true,
                        LocalDate.of(2026, 3, 15), 1, 1, new BigDecimal("9.8"))));
        when(assetRepo.findByProviderIdOrderByIdAsc(5)).thenReturn(List.of());
        when(vulnRepo.findWithDetailsByProviderIdAndStatusIn(eq(5), any())).thenReturn(List.of(sample));

        mockMvc.perform(get("/api/vulnerabilities").header("Authorization", "Bearer " + viewerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].internalCode").value("VFU-0012"));

        mockMvc.perform(get("/api/providers/5/report").header("Authorization", "Bearer " + viewerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doraRiskStatus").value("AT_RISK"));

        String validCreateJson = """
                {
                  "internalCode": "VFU-0050",
                  "cveId": "CVE-2026-90050",
                  "title": "Fallo critico de validacion",
                  "description": "Descripcion detallada de prueba tecnica",
                  "cvssVersion": "3.1",
                  "cvssVector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                  "cvssScore": 9.8,
                  "severity": "CRITICAL",
                  "affectedAssetIds": [8]
                }
                """;

        mockMvc.perform(post("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        mockMvc.perform(post("/api/assets")
                        .header("Authorization", "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetCode\":\"AST-01\",\"name\":\"API\",\"assetType\":\"API_SERVICE\",\"criticality\":\"HIGH\",\"environment\":\"PRODUCTION\",\"ownerDepartment\":\"IT\",\"providerId\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"RESUELTA\",\"justification\":\"Intento de cambio por viewer\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        when(vulnService.createVulnerability(any(VulnerabilityCreateCommand.class), any(User.class)))
                .thenReturn(sample);
        mockMvc.perform(post("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internalCode").value("VFU-0012"));

        when(vulnService.changeStatus(eq(12), eq(VulnerabilityStatus.RESUELTA), anyString(), any(), any(), any(User.class)))
                .thenReturn(sample);
        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"RESUELTA\",\"justification\":\"Parche desplegado y verificado\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"CERRADA\",\"justification\":\"Intento de cierre por analista\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        String providerJson = """
                {
                  "providerCode": "PROV-006",
                  "name": "SecCloud Iberia S.L.",
                  "providedService": "Gestion Kubernetes DORA",
                  "criticality": "HIGH",
                  "contractReference": "CTR-2026-06",
                  "contractStatus": "ACTIVE",
                  "reviewDate": "2026-10-01",
                  "contactEmail": "dora@seccloud.es",
                  "countryCode": "ES",
                  "slaAvailabilityPct": 99.95
                }
                """;

        mockMvc.perform(post("/api/providers")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(providerJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        when(vulnService.changeStatus(eq(12), eq(VulnerabilityStatus.CERRADA), anyString(), any(), any(), any(User.class)))
                .thenReturn(sample);
        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"CERRADA\",\"justification\":\"Cierre auditado por CISO admin\"}"))
                .andExpect(status().isOk());

        when(provRepo.saveAndFlush(any(TicProvider.class))).thenAnswer(inv -> {
            TicProvider p = inv.getArgument(0);
            p.setId(6);
            return p;
        });
        mockMvc.perform(post("/api/providers")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(providerJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.providerCode").value("PROV-006"));

        mockMvc.perform(get("/api/reports/export?format=CSV")
                        .header("Authorization", "Bearer " + viewerJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));

        mockMvc.perform(get("/api/reports/export?format=CSV")
                        .header("Authorization", "Bearer " + analystJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"vulnfollowup-report.csv\""))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("VFU-0012")));
    }

    @Test
    @DisplayName("Incoherencia CVSS (9.8 con LOW) devuelve 400 CVSS_COHERENCE_VIOLATION")
    void cvssIncoherenceReturns400() throws Exception {
        String analystJwt = jwtService.generateToken(analystUser);
        when(vulnService.createVulnerability(any(VulnerabilityCreateCommand.class), any(User.class)))
                .thenAnswer(inv -> {
                    VulnerabilityCreateCommand cmd = inv.getArgument(0);
                    CvssValidator.validate(cmd.cvssVersion(), cmd.cvssVector(), cmd.cvssScore(), cmd.severity());
                    return new Vulnerability();
                });

        String badCvssJson = """
                {
                  "internalCode": "VFU-0094",
                  "cveId": "CVE-2026-90094",
                  "title": "Vulnerabilidad con CVSS incoherente",
                  "description": "Nota 9.8 declarada como severidad LOW",
                  "cvssVersion": "3.1",
                  "cvssVector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                  "cvssScore": 9.8,
                  "severity": "LOW",
                  "affectedAssetIds": [8]
                }
                """;

        mockMvc.perform(post("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badCvssJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CVSS_COHERENCE_VIOLATION"));

        String malformedVectorJson = """
                {
                  "internalCode": "VFU-0096",
                  "cveId": "CVE-2026-90096",
                  "title": "Vulnerabilidad con vector CVSS malformado",
                  "description": "Vector con prefijo correcto pero metricas invalidas",
                  "cvssVersion": "3.1",
                  "cvssVector": "CVSS:3.1/BASURA",
                  "cvssScore": 9.8,
                  "severity": "CRITICAL",
                  "affectedAssetIds": [8]
                }
                """;

        mockMvc.perform(post("/api/vulnerabilities")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedVectorJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CVSS_COHERENCE_VIOLATION"));
    }

    @Test
    @DisplayName("Usuario borrado o desactivado con JWT firmado recibe 401 Unauthorized (sin sintesis en memoria)")
    void rejectsDeletedOrInactiveUserJwt() throws Exception {
        User deletedUser = new User("ghost_user", "ghost@vfu.eu", "Ghost", "$2b$12$hash", UserRole.ADMIN);
        deletedUser.setId(99);
        String ghostJwt = jwtService.generateToken(deletedUser);
        when(userRepo.findByUsername("ghost_user")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/vulnerabilities").header("Authorization", "Bearer " + ghostJwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        User disabledUser = new User("disabled_user", "off@vfu.eu", "Off", "$2b$12$hash", UserRole.ANALYST);
        disabledUser.setId(98);
        disabledUser.setActive(false);
        String disabledJwt = jwtService.generateToken(disabledUser);
        when(userRepo.findByUsername("disabled_user")).thenReturn(Optional.of(disabledUser));

        mockMvc.perform(get("/api/vulnerabilities").header("Authorization", "Bearer " + disabledJwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("GlobalExceptionHandler mapea 404, 409 (duplicado y bloqueo optimista), 400 tipo, 405 y 500 saneado")
    void globalExceptionHandlerContracts() throws Exception {
        String adminJwt = jwtService.generateToken(adminUser);

        when(vulnService.findWithDetailsById(9999))
                .thenThrow(new ResourceNotFoundException("No se encontró la vulnerabilidad con id: 9999"));
        mockMvc.perform(get("/api/vulnerabilities/9999").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/vulnerabilities/no-es-un-entero").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(delete("/api/dashboard/summary").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));

        when(vulnService.changeStatus(eq(12), eq(VulnerabilityStatus.RESUELTA), anyString(), any(), any(), any(User.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(Vulnerability.class, 12));
        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"RESUELTA\",\"justification\":\"Intento con version obsoleta\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        when(provRepo.saveAndFlush(any(TicProvider.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));
        String providerJson = """
                {
                  "providerCode": "PROV-005",
                  "name": "HostingSur S.L.",
                  "providedService": "Pasarela de pagos",
                  "criticality": "HIGH",
                  "contractReference": "CTR-2026-05",
                  "contractStatus": "ACTIVE",
                  "reviewDate": "2026-10-01",
                  "contactEmail": "dora@hostingsur.es",
                  "countryCode": "ES",
                  "slaAvailabilityPct": 99.95
                }
                """;
        mockMvc.perform(post("/api/providers")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(providerJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));

        when(vulnService.findWithDetailsById(777))
                .thenThrow(new RuntimeException("SELECT * FROM secret_internal_table failed"));
        mockMvc.perform(get("/api/vulnerabilities/777").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("Se ha producido un error interno inesperado"));
    }

    @Test
    @DisplayName("POST /api/vulnerabilities/import usa ExecutorService, acepta camelCase/snake_case, limita a 500 y reporta rollback exacto")
    void batchImportConcurrentValidationCamelCaseAndRollbackReport() throws Exception {
        String analystJwt = jwtService.generateToken(analystUser);

        // 1. Lote válido en camelCase (contrato OpenAPI) con wrapper { sourceFileName, items }
        String camelCaseBatch = """
                {
                  "sourceFileName": "openapi-batch.json",
                  "items": [
                    {
                      "internalCode": "VFU-0401",
                      "cveId": "CVE-2026-90401",
                      "title": "Fallo camelCase 1",
                      "description": "Descripcion valida en formato OpenAPI camelCase",
                      "cvssVersion": "3.1",
                      "cvssVector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                      "cvssScore": 9.8,
                      "severity": "CRITICAL",
                      "status": "ABIERTA",
                      "affectedAssetIds": [8]
                    },
                    {
                      "internalCode": "VFU-0402",
                      "cveId": "CVE-2026-90402",
                      "title": "Fallo camelCase 2",
                      "description": "Segundo registro valido en formato OpenAPI camelCase",
                      "cvssVersion": "4.0",
                      "cvssVector": "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:H/VI:H/VA:H/SC:N/SI:N/SA:N",
                      "cvssScore": 9.3,
                      "severity": "CRITICAL",
                      "status": "ABIERTA",
                      "affectedAssetIds": [8]
                    }
                  ]
                }
                """;
        when(vulnService.importVulnerabilitiesFromJsonString(anyString(), any(User.class)))
                .thenReturn(List.of(new Vulnerability(), new Vulnerability()));

        mockMvc.perform(post("/api/vulnerabilities/import")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(camelCaseBatch))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMMITTED"))
                .andExpect(jsonPath("$.rolledBack").value(false))
                .andExpect(jsonPath("$.totalSubmitted").value(2))
                .andExpect(jsonPath("$.insertedCount").value(2))
                .andExpect(jsonPath("$.workerThreadsUsed").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // 2. Lote corrupto (registro #2 incoherente) devuelve 400 + ROLLED_BACK_ON_ERROR + índice exacto
        String corruptBatch = """
                [
                  {
                    "internal_code": "VFU-0501",
                    "title": "Registro valido 1",
                    "description": "Descripcion valida 1",
                    "cvss_version": "3.1",
                    "cvss_vector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                    "cvss_score": 9.8,
                    "severity": "CRITICAL",
                    "status": "ABIERTA",
                    "affected_asset_ids": [8]
                  },
                  {
                    "internal_code": "VFU-0094",
                    "title": "Registro corrupto 2",
                    "description": "Nota 9.8 con LOW",
                    "cvss_version": "3.1",
                    "cvss_vector": "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                    "cvss_score": 9.8,
                    "severity": "LOW",
                    "status": "ABIERTA",
                    "affected_asset_ids": [8]
                  }
                ]
                """;

        mockMvc.perform(post("/api/vulnerabilities/import")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corruptBatch))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ROLLED_BACK_ON_ERROR"))
                .andExpect(jsonPath("$.rolledBack").value(true))
                .andExpect(jsonPath("$.insertedCount").value(0))
                .andExpect(jsonPath("$.errors[0].index").value(2))
                .andExpect(jsonPath("$.errors[0].internalCode").value("VFU-0094"));

        // 3. Lote de 501 elementos rechazado con 400 (límite máximo 500)
        StringBuilder overLimit = new StringBuilder("[");
        for (int i = 0; i < 501; i++) {
            if (i > 0) overLimit.append(',');
            overLimit.append("{\"internal_code\":\"VFU-").append(1000 + i).append("\"}");
        }
        overLimit.append(']');

        mockMvc.perform(post("/api/vulnerabilities/import")
                        .header("Authorization", "Bearer " + analystJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overLimit.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("Bloque 3: remediation_comments en detalle, openVulnerabilitiesCount real en /api/assets e isCriticalThirdParty DORA")
    void remediationCommentsAssetCountsAndCriticalThirdPartyDora() throws Exception {
        String adminJwt = jwtService.generateToken(adminUser);

        // 1. Comentario técnico en detalle tras PATCH /{id}/status
        Vulnerability sample = new Vulnerability();
        sample.setId(12);
        sample.setInternalCode("VFU-0012");
        sample.setTitle("RCE en pasarela de pagos");
        sample.setDescription("Descripcion tecnica");
        sample.setStatus(VulnerabilityStatus.RESUELTA);
        sample.applyCvssSnapshot(CvssVersion.V3_1, "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                new BigDecimal("9.8"), CvssSeverity.CRITICAL);

        RemediationComment rc = new RemediationComment(
                sample, analystUser, "WAF actualizado con regla OWASP", "https://tickets.vfu.eu/INC-12");
        when(vulnService.changeStatus(eq(12), eq(VulnerabilityStatus.RESUELTA), anyString(),
                eq("WAF actualizado con regla OWASP"), eq("https://tickets.vfu.eu/INC-12"), any(User.class)))
                .thenReturn(sample);
        when(commentRepo.findByVulnerabilityIdOrderByCreatedAtAscIdAsc(12)).thenReturn(List.of(rc));

        mockMvc.perform(patch("/api/vulnerabilities/12/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newStatus": "RESUELTA",
                                  "justification": "Parche validado en staging y produccion",
                                  "commentText": "WAF actualizado con regla OWASP",
                                  "evidenceUrl": "https://tickets.vfu.eu/INC-12"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments[0].commentText").value("WAF actualizado con regla OWASP"))
                .andExpect(jsonPath("$.comments[0].evidenceUrl").value("https://tickets.vfu.eu/INC-12"))
                .andExpect(jsonPath("$.comments[0].username").value("analyst_soc"));

        // 2. GET /api/assets devuelve openVulnerabilitiesCount real (> 0) desde consulta agregada
        TicProvider hs = new TicProvider("PROV-005", "HostingSur S.L.", "Pagos",
                ProviderCriticality.HIGH, "CTR-05", LocalDate.of(2026, 3, 15), "sec@hs.es");
        hs.setId(5);
        Asset apiPagos = new Asset("AST-PAY-008", "API de pagos", "API_SERVICE",
                ProviderCriticality.CRITICAL, "Finanzas", hs);
        apiPagos.setId(8);
        when(assetRepo.findAll(
                org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<Asset>>any(),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(apiPagos)));
        List<Object[]> countRows = new ArrayList<>();
        countRows.add(new Object[] {8, 3L});
        when(vulnAssetRepo.countOpenVulnerabilitiesByAssetIds(List.of(8))).thenReturn(countRows);

        mockMvc.perform(get("/api/assets?page=0&size=10").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].assetCode").value("AST-PAY-008"))
                .andExpect(jsonPath("$.content[0].openVulnerabilitiesCount").value(3));

        // 3. DORA isCriticalThirdParty=true rechazado si criticality=LOW (400) y aceptado en HIGH
        String invalidDoraProvider = """
                {
                  "providerCode": "PROV-099",
                  "name": "LowRisk Vendor S.L.",
                  "providedService": "Soporte ofimatico",
                  "criticality": "LOW",
                  "isCriticalThirdParty": true,
                  "contractReference": "CTR-99",
                  "contractStatus": "ACTIVE",
                  "reviewDate": "2026-12-01",
                  "contactEmail": "info@lowrisk.es",
                  "countryCode": "ES",
                  "slaAvailabilityPct": 99.50
                }
                """;
        mockMvc.perform(post("/api/providers")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidDoraProvider))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("Bloque 4: Cabeceras HTTP de seguridad (nosniff, DENY, no-referrer, no-store y HSTS bajo HTTPS)")
    void emitsHardenedHttpSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/health").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Strict-Transport-Security",
                        org.hamcrest.Matchers.containsString("max-age=31536000")));
    }
}
