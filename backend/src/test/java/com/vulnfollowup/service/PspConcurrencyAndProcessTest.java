package com.vulnfollowup.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.dto.VulnerabilityCreateCommand;
import com.vulnfollowup.dto.VulnerabilityImportDto;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.CvssVersion;
import com.vulnfollowup.model.enums.VulnerabilityStatus;
import com.vulnfollowup.support.OfficialDatabaseScripts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias y de estrés para los 3 pilares de Programación de Servicios y Procesos (PSP 2.º DAM):
 * <ol>
 *   <li>Demostración separada de condición de carrera (contador sin sincronizar pierde incrementos)
 *       frente a exclusión mutua ({@code ReentrantLock} + {@code AtomicInteger}: 0 pérdidas).</li>
 *   <li>Validación concurrente de lotes CVSS con {@code ThreadPoolExecutor} ({@code ExecutorService}).</li>
 *   <li>Generación de informes CSV/HTML en subproceso del SO con {@code ProcessBuilder},
 *       protección frente a CSV Formula Injection, XSS y modo fat-JAR autocontenido.</li>
 * </ol>
 */
class PspConcurrencyAndProcessTest {

    private PspConcurrencyAndProcessService pspService;

    @BeforeEach
    void setUp() {
        pspService = new PspConcurrencyAndProcessService();
    }

    @AfterEach
    void tearDown() {
        pspService.shutdownGracefully();
    }

    @Test
    @DisplayName("PSP 1: Bloque separado demuestra race condition sin lock y 0 pérdidas con ReentrantLock + AtomicInteger")
    void demonstratesRaceConditionSeparatelyAndProtectedZeroLoss() throws InterruptedException {
        int threads = 32;
        int incrementsPerThread = 1_500;
        int expectedTotal = threads * incrementsPerThread;

        // Bloque A: contador SIN sincronización en bucle independiente (sin ReentrantLock en el mismo ciclo)
        CountDownLatch unsafeStart = new CountDownLatch(1);
        CountDownLatch unsafeDone = new CountDownLatch(threads);
        ExecutorService unsafePool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) {
            unsafePool.submit(() -> {
                try {
                    unsafeStart.await();
                    for (int j = 0; j < incrementsPerThread; j++) {
                        pspService.recordTriagedUnsafe();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    unsafeDone.countDown();
                }
            });
        }
        unsafeStart.countDown();
        assertTrue(unsafeDone.await(20, TimeUnit.SECONDS), "El bloque sin lock debe finalizar dentro del timeout");
        unsafePool.shutdown();

        assertTrue(pspService.getUnsafeTotalCounter() < expectedTotal,
                "Sin sincronización debe producirse condición de carrera con pérdida de actualizaciones (obtenido="
                        + pspService.getUnsafeTotalCounter() + ", esperado=" + expectedTotal + ")");

        // Bloque B: contadores PROTEGIDOS con ReentrantLock y AtomicInteger (0 pérdidas garantizadas)
        CountDownLatch safeStart = new CountDownLatch(1);
        CountDownLatch safeDone = new CountDownLatch(threads);
        ExecutorService safePool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) {
            safePool.submit(() -> {
                try {
                    safeStart.await();
                    for (int j = 0; j < incrementsPerThread; j++) {
                        pspService.recordTriagedSafely(CvssSeverity.CRITICAL);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    safeDone.countDown();
                }
            });
        }
        safeStart.countDown();
        assertTrue(safeDone.await(20, TimeUnit.SECONDS), "El bloque protegido debe finalizar dentro del timeout");
        safePool.shutdown();

        assertEquals(expectedTotal, pspService.getLockedTotalCounter(),
                "El contador protegido con ReentrantLock nunca pierde incrementos");
        assertEquals(expectedTotal, pspService.getAtomicCriticalCounter(),
                "El contador AtomicInteger de críticas nunca pierde incrementos");
        assertEquals(expectedTotal, pspService.getSeveritySnapshot().get(CvssSeverity.CRITICAL));
    }

    @Test
    @DisplayName("PSP 2: ThreadPoolExecutor valida lotes CVSS y detecta índices exactos (#4 VFU-0094 y #5 VFU-0095)")
    void executorServiceValidatesCvssBatchAndImportDtosInParallel() throws Exception {
        List<VulnerabilityCreateCommand> validBatch = new ArrayList<>();
        for (int i = 1; i <= 16; i++) {
            validBatch.add(new VulnerabilityCreateCommand(
                    String.format("VFU-%04d", 100 + i),
                    String.format("CVE-2026-%05d", 10000 + i),
                    "Vulnerabilidad concurrente #" + i,
                    "Validación paralela en pool de hilos PSP",
                    VulnerabilityStatus.ABIERTA,
                    CvssVersion.V3_1,
                    "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                    new BigDecimal("9.8"),
                    CvssSeverity.CRITICAL,
                    null,
                    null,
                    LocalDate.now(),
                    null,
                    List.of(8)
            ));
        }

        Set<String> workers = pspService.validateBatchConcurrently(validBatch);
        assertFalse(workers.isEmpty());
        assertTrue(workers.stream().allMatch(name -> name.startsWith("vfu-psp-worker-")),
                "Las tareas deben ejecutarse en hilos nombrados del pool: " + workers);
        assertEquals(16, pspService.getLockedTotalCounter());

        // Validación paralela del fichero oficial corrupto vulnerabilities_invalid_rollback_test.json
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        List<VulnerabilityImportDto> corruptDtos = mapper.readValue(
                Files.readString(OfficialDatabaseScripts.DEFAULT_ROLLBACK_JSON_PATH),
                new TypeReference<List<VulnerabilityImportDto>>() { }
        );
        var report = pspService.validateImportBatchConcurrently(corruptDtos);
        assertFalse(report.isValid());
        assertFalse(report.workerThreads().isEmpty());
        assertEquals(2, report.errors().size(), "Debe detectar exactamente los 2 registros corruptos (#4 y #5)");
        assertEquals(4, report.errors().get(0).index());
        assertEquals("VFU-0094", report.errors().get(0).internalCode());
        assertEquals(5, report.errors().get(1).index());
        assertEquals("VFU-0095", report.errors().get(1).internalCode());
    }

    @Test
    @DisplayName("PSP 3: ProcessBuilder exporta CSV/HTML neutralizando CSV Formula Injection y XSS, y soporta modo fat-JAR")
    void processBuilderExportsSanitizedCsvHtmlAndSupportsStandaloneFatJarWorker() throws Exception {
        List<VulnerabilitySummaryDto> sampleItems = List.of(
                new VulnerabilitySummaryDto(
                        12,
                        "VFU-0012",
                        "CVE-2024-21762",
                        "=CMD|' /C calc'!A0 <script>alert('xss')</script>",
                        "PENDIENTE DE REMEDIACIÓN",
                        "3.1",
                        "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                        new BigDecimal("9.8"),
                        CvssSeverity.CRITICAL,
                        2,
                        "analyst_soc",
                        LocalDate.of(2026, 2, 10),
                        LocalDate.of(2026, 3, 1),
                        2,
                        "+HostingSur S.L."
                )
        );

        String csvReport = pspService.generateReportViaOsProcess("CSV", sampleItems);
        assertTrue(csvReport.contains("internal_code,cve_id,title,cvss_version,cvss_score,severity,status,primary_provider"));
        assertTrue(csvReport.contains("'=CMD|"), "Las fórmulas iniciadas por '=' deben neutralizarse con apóstrofo");
        assertTrue(csvReport.contains("'+HostingSur S.L."), "Las celdas iniciadas por '+' deben neutralizarse");

        String htmlReport = pspService.generateReportViaOsProcess("HTML", sampleItems);
        assertTrue(htmlReport.contains("<!DOCTYPE html>"));
        assertFalse(htmlReport.contains("<script>"), "Las etiquetas HTML deben escaparse para prevenir XSS");
        assertTrue(htmlReport.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"));

        assertThrows(IllegalArgumentException.class,
                () -> pspService.generateReportViaOsProcess("EXE", sampleItems));

        // Verificar que la extracción autocontenida del worker (ruta usada dentro de fat-JAR) funciona en subproceso OS
        Path stagedDir = PspConcurrencyAndProcessService.stageStandaloneWorkerClass();
        Path inTsv = Files.createTempFile("vfu-fatjar-in-", ".tsv");
        Path outCsv = Files.createTempFile("vfu-fatjar-out-", ".csv");
        try {
            Files.writeString(inTsv, "VFU-0012\tCVE-2024-21762\t-Formula\t3.1\t9.8\tCRITICAL\tABIERTA\t@Provider\n");
            String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String log = pspService.executeSubprocessWithTimeout(List.of(
                    javaBin, "-cp", stagedDir.toAbsolutePath().toString(),
                    PspReportWorker.class.getName(), "CSV",
                    inTsv.toAbsolutePath().toString(), outCsv.toAbsolutePath().toString()
            ), 15);
            assertTrue(log.contains("OK:CSV:rows=1"));
            String standaloneCsv = Files.readString(outCsv);
            assertTrue(standaloneCsv.contains("'-Formula"));
            assertTrue(standaloneCsv.contains("'@Provider"));
        } finally {
            Files.deleteIfExists(inTsv);
            Files.deleteIfExists(outCsv);
            try (var walk = Files.walk(stagedDir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) { }
                });
            }
        }
    }
}
