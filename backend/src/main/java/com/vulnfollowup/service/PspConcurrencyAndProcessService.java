package com.vulnfollowup.service;

import com.vulnfollowup.dto.ApiDtos.BatchImportErrorDto;
import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.dto.VulnerabilityCreateCommand;
import com.vulnfollowup.dto.VulnerabilityImportDto;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.CvssVersion;
import com.vulnfollowup.model.enums.VulnerabilityStatus;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Servicio que implementa los 3 pilares obligatorios de Programación de Servicios y Procesos (PSP 2.º DAM):
 * <ol>
 *   <li>Protección de recurso compartido en memoria con {@link ReentrantLock} y {@link AtomicInteger}
 *       frente a condiciones de carrera.</li>
 *   <li>Validación concurrente de lotes CVSS mediante {@link ThreadPoolExecutor} ({@code ExecutorService} acotado).</li>
 *   <li>Generación de informes ejecutivos CSV/HTML en un subproceso aislado del SO con {@link ProcessBuilder}
 *       (sin interpolación de shell, lectura asíncrona de stdout para respetar timeout y soporte fat-JAR).</li>
 * </ol>
 */
@Service
public class PspConcurrencyAndProcessService {

    public static final int WORKER_THREADS = 4;
    private static final long PROCESS_TIMEOUT_SECONDS = 20L;

    public record ConcurrentBatchValidationResult(
            Set<String> workerThreads,
            List<BatchImportErrorDto> errors
    ) {
        public boolean isValid() {
            return errors.isEmpty();
        }
    }

    private final ReentrantLock triageLock = new ReentrantLock();
    private final AtomicInteger atomicCriticalCounter = new AtomicInteger(0);
    private final Map<CvssSeverity, Integer> severityTriageMap = new EnumMap<>(CvssSeverity.class);
    private int lockedTotalCounter = 0;
    private int unsafeTotalCounter = 0;

    private final AtomicInteger threadSeq = new AtomicInteger(1);
    private final ThreadPoolExecutor batchExecutor = new ThreadPoolExecutor(
            WORKER_THREADS,
            WORKER_THREADS * 2,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(512),
            r -> {
                Thread t = new Thread(r, "vfu-psp-worker-" + threadSeq.getAndIncrement());
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    public PspConcurrencyAndProcessService() {
        resetCounters();
    }

    /**
     * Incrementa el contador compartido sin sincronización para demostrar la condición de carrera
     * (race condition) bajo concurrencia en las pruebas de estrés de PSP.
     */
    public void recordTriagedUnsafe() {
        int current = unsafeTotalCounter;
        Thread.yield();
        unsafeTotalCounter = current + 1;
    }

    /**
     * Incrementa los contadores compartidos en memoria protegiendo la sección crítica
     * con exclusión mutua ({@link ReentrantLock}) y variables atómicas ({@link AtomicInteger}).
     */
    public void recordTriagedSafely(CvssSeverity severity) {
        if (severity == CvssSeverity.CRITICAL) {
            atomicCriticalCounter.incrementAndGet();
        }
        triageLock.lock();
        try {
            lockedTotalCounter++;
            if (severity != null) {
                severityTriageMap.merge(severity, 1, Integer::sum);
            }
        } finally {
            triageLock.unlock();
        }
    }

    public int getLockedTotalCounter() {
        triageLock.lock();
        try {
            return lockedTotalCounter;
        } finally {
            triageLock.unlock();
        }
    }

    public int getUnsafeTotalCounter() {
        return unsafeTotalCounter;
    }

    public int getAtomicCriticalCounter() {
        return atomicCriticalCounter.get();
    }

    public Map<CvssSeverity, Integer> getSeveritySnapshot() {
        triageLock.lock();
        try {
            return new EnumMap<>(severityTriageMap);
        } finally {
            triageLock.unlock();
        }
    }

    public final void resetCounters() {
        triageLock.lock();
        try {
            lockedTotalCounter = 0;
            unsafeTotalCounter = 0;
            atomicCriticalCounter.set(0);
            for (CvssSeverity sev : CvssSeverity.values()) {
                severityTriageMap.put(sev, 0);
            }
        } finally {
            triageLock.unlock();
        }
    }

    /**
     * Valida en paralelo un lote de comandos CVSS usando el pool de hilos ({@code ExecutorService}).
     * Devuelve el conjunto de nombres de hilos trabajadores que participaron.
     */
    public Set<String> validateBatchConcurrently(List<VulnerabilityCreateCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return Set.of();
        }
        Set<String> workerNames = ConcurrentHashMap.newKeySet();
        List<CompletableFuture<Void>> futures = new ArrayList<>(commands.size());

        for (VulnerabilityCreateCommand cmd : commands) {
            futures.add(CompletableFuture.runAsync(() -> {
                workerNames.add(Thread.currentThread().getName());
                CvssValidator.validate(cmd.cvssVersion(), cmd.cvssVector(), cmd.cvssScore(), cmd.severity());
                recordTriagedSafely(cmd.severity());
            }, batchExecutor));
        }

        try {
            for (CompletableFuture<Void> future : futures) {
                future.join();
            }
        } catch (CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException runtimeEx) {
                throw runtimeEx;
            }
            throw new IllegalStateException("Error en validación concurrente: " + ex.getMessage(), ex);
        }
        return workerNames;
    }

    /**
     * Prevalida en paralelo un lote de {@link VulnerabilityImportDto} usando {@link ThreadPoolExecutor},
     * recopilando todos los errores con índice exacto (1-based), código interno y campo afectado,
     * además de registrar los hilos trabajadores reales empleados.
     */
    public ConcurrentBatchValidationResult validateImportBatchConcurrently(List<VulnerabilityImportDto> items) {
        if (items == null || items.isEmpty()) {
            return new ConcurrentBatchValidationResult(Set.of(), List.of());
        }
        Set<String> workerNames = ConcurrentHashMap.newKeySet();
        List<BatchImportErrorDto> errors = new CopyOnWriteArrayList<>();
        List<CompletableFuture<Void>> futures = new ArrayList<>(items.size());

        for (int i = 0; i < items.size(); i++) {
            final int oneBasedIndex = i + 1;
            final VulnerabilityImportDto dto = items.get(i);
            futures.add(CompletableFuture.runAsync(() -> {
                workerNames.add(Thread.currentThread().getName());
                if (dto == null) {
                    errors.add(new BatchImportErrorDto(
                            oneBasedIndex, "UNKNOWN", "item", "El registro #" + oneBasedIndex + " está vacío"));
                    return;
                }
                String code = dto.getInternalCode() != null ? dto.getInternalCode() : "UNKNOWN";
                try {
                    if (dto.getInternalCode() == null || dto.getInternalCode().isBlank()) {
                        throw new BusinessRuleViolationException("El campo internal_code es obligatorio");
                    }
                    if (dto.getTitle() == null || dto.getTitle().isBlank()) {
                        throw new BusinessRuleViolationException("El campo title es obligatorio");
                    }
                    if (dto.getDescription() == null || dto.getDescription().isBlank()) {
                        throw new BusinessRuleViolationException("El campo description es obligatorio");
                    }
                    if (dto.getStatus() != null && !dto.getStatus().isBlank()) {
                        VulnerabilityStatus.fromDbValue(dto.getStatus());
                    }
                    CvssVersion version = CvssVersion.fromDbValue(dto.getCvssVersion());
                    CvssSeverity severity = CvssSeverity.fromDbValue(dto.getSeverity());
                    CvssValidator.validate(version, dto.getCvssVector(), dto.getCvssScore(), severity);
                    recordTriagedSafely(severity);
                } catch (IllegalArgumentException ex) {
                    errors.add(new BatchImportErrorDto(
                            oneBasedIndex,
                            code,
                            inferFieldFromMessage(ex.getMessage()),
                            ex.getMessage() != null ? ex.getMessage() : "Error de validación"
                    ));
                }
            }, batchExecutor));
        }

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        List<BatchImportErrorDto> sortedErrors = errors.stream()
                .sorted(Comparator.comparingInt(BatchImportErrorDto::index))
                .toList();
        return new ConcurrentBatchValidationResult(Set.copyOf(workerNames), sortedErrors);
    }

    /**
     * Lanza un subproceso del sistema operativo independiente mediante {@link ProcessBuilder}
     * (sin interpolación de shell) para compilar un informe ejecutivo CSV o HTML.
     * Compatible tanto con ejecución directa ({@code target/classes}) como con fat-JAR ({@code java -jar}).
     */
    public String generateReportViaOsProcess(String format, List<VulnerabilitySummaryDto> items) {
        if (format == null || format.isBlank()) {
            throw new BusinessRuleViolationException("El parámetro format es obligatorio (CSV o HTML)");
        }
        String normalizedFormat = format.trim().toUpperCase(Locale.ROOT);
        if (!"CSV".equals(normalizedFormat) && !"HTML".equals(normalizedFormat)) {
            throw new BusinessRuleViolationException(
                    "Formato de informe no soportado: " + format + " (use CSV o HTML)");
        }

        Path inputTsv = null;
        Path outputReport = null;
        Path tempWorkerDir = null;
        try {
            inputTsv = Files.createTempFile("vfu-report-in-", ".tsv");
            outputReport = Files.createTempFile("vfu-report-out-", "." + normalizedFormat.toLowerCase(Locale.ROOT));

            List<String> lines = new ArrayList<>();
            if (items != null) {
                for (VulnerabilitySummaryDto v : items) {
                    lines.add(String.join("\t",
                            cleanTab(v.internalCode()),
                            cleanTab(v.cveId()),
                            cleanTab(v.title()),
                            cleanTab(v.cvssVersion()),
                            v.cvssScore() != null ? v.cvssScore().toPlainString() : "",
                            v.severity() != null ? v.severity().getDbValue() : "",
                            cleanTab(v.status()),
                            cleanTab(v.primaryProviderName())
                    ));
                }
            }
            Files.write(inputTsv, lines, StandardCharsets.UTF_8);

            String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String workerClasspath = resolveExplodedClasspath();
            if (workerClasspath == null) {
                // Entorno Spring Boot fat-JAR (BOOT-INF/classes): extraer el bytecode autocontenido de PspReportWorker
                tempWorkerDir = stageStandaloneWorkerClass();
                workerClasspath = tempWorkerDir.toAbsolutePath().toString();
            }

            List<String> command = List.of(
                    javaBin,
                    "-cp",
                    workerClasspath,
                    PspReportWorker.class.getName(),
                    normalizedFormat,
                    inputTsv.toAbsolutePath().toString(),
                    outputReport.toAbsolutePath().toString()
            );

            executeSubprocessWithTimeout(command, PROCESS_TIMEOUT_SECONDS);
            return Files.readString(outputReport, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Error de E/S lanzando ProcessBuilder: " + ex.getMessage(), ex);
        } finally {
            deleteQuietly(inputTsv);
            deleteQuietly(outputReport);
            deleteDirectoryQuietly(tempWorkerDir);
        }
    }

    /**
     * Ejecuta un subproceso con lectura concurrente de stdout/stderr para que el timeout
     * ({@code waitFor}) nunca quede bloqueado por un subproceso colgado con el pipe abierto.
     */
    String executeSubprocessWithTimeout(List<String> command, long timeoutSeconds) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);

        Process process;
        try {
            process = pb.start();
        } catch (IOException ex) {
            throw new IllegalStateException("Error arrancando subproceso OS: " + ex.getMessage(), ex);
        }

        CompletableFuture<String> outputFuture = CompletableFuture.supplyAsync(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            } catch (IOException ex) {
                return "IO_STREAM_CLOSED:" + ex.getMessage();
            }
        });

        try {
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(2, TimeUnit.SECONDS);
                outputFuture.cancel(true);
                throw new IllegalStateException(
                        "Timeout (" + timeoutSeconds + "s) superado en el proceso ProcessBuilder de informes");
            }
            String processLog;
            try {
                processLog = outputFuture.get(5, TimeUnit.SECONDS);
            } catch (TimeoutException | ExecutionException ex) {
                processLog = "";
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException(
                        "El proceso externo de informes terminó con código " + process.exitValue() + ": " + processLog);
            }
            return processLog;
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            outputFuture.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ejecución de ProcessBuilder interrumpida", ex);
        }
    }

    /**
     * Resuelve el directorio de clases descomprimidas en entorno desarrollo/test; devuelve {@code null}
     * si la aplicación se está ejecutando empaquetada dentro de un fat-JAR de Spring Boot.
     */
    private static String resolveExplodedClasspath() {
        try {
            URI location = PspReportWorker.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            String raw = location.toString();
            if ("file".equalsIgnoreCase(location.getScheme()) && !raw.contains("BOOT-INF")) {
                Path path = Path.of(location);
                if (Files.isDirectory(path)) {
                    return path.toAbsolutePath().toString();
                }
            }
        } catch (Exception ignored) {
            // Se utilizará extracción autocontenida del worker
        }
        return null;
    }

    /**
     * Extrae la clase {@link PspReportWorker} (sin dependencias externas) a un directorio temporal
     * aislado para que {@code java -cp <tempDir> com.vulnfollowup.service.PspReportWorker} funcione
     * exactamente igual al ejecutar la aplicación desde un fat-JAR ({@code java -jar}).
     */
    static Path stageStandaloneWorkerClass() throws IOException {
        Path tempRoot = Files.createTempDirectory("vfu-psp-worker-cp-");
        String resourcePath = "/" + PspReportWorker.class.getName().replace('.', '/') + ".class";
        Path targetClassFile = tempRoot.resolve(PspReportWorker.class.getName().replace('.', '/') + ".class");
        Files.createDirectories(targetClassFile.getParent());
        try (InputStream in = PspReportWorker.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IOException("No se encontró el bytecode de " + resourcePath);
            }
            Files.copy(in, targetClassFile, StandardCopyOption.REPLACE_EXISTING);
        }
        return tempRoot;
    }

    public static String inferFieldFromMessage(String message) {
        if (message == null) {
            return "item";
        }
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("cvss_vector") || lower.contains("vector")) return "cvssVector";
        if (lower.contains("cvss_version") || lower.contains("versión")) return "cvssVersion";
        if (lower.contains("cvss_score") || lower.contains("puntuación") || lower.contains("nota")) return "cvssScore";
        if (lower.contains("severity") || lower.contains("severidad")) return "severity";
        if (lower.contains("internal_code")) return "internalCode";
        if (lower.contains("cve_id")) return "cveId";
        if (lower.contains("title")) return "title";
        if (lower.contains("description")) return "description";
        if (lower.contains("activo")) return "affectedAssetIds";
        if (lower.contains("usuario asignado")) return "assignedTo";
        if (lower.contains("status") || lower.contains("estado")) return "status";
        return "item";
    }

    @PreDestroy
    public void shutdownGracefully() {
        batchExecutor.shutdown();
        try {
            if (!batchExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                batchExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            batchExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static String cleanTab(String val) {
        return val == null ? "" : val.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static void deleteQuietly(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
            }
        }
    }

    private static void deleteDirectoryQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(PspConcurrencyAndProcessService::deleteQuietly);
        } catch (IOException ignored) {
        }
    }
}
