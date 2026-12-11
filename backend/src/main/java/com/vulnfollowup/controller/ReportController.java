package com.vulnfollowup.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.VulnerabilityStatus;
import com.vulnfollowup.service.PspConcurrencyAndProcessService;
import com.vulnfollowup.service.VulnerabilityService;

/**
 * Controlador REST para la exportación de informes ejecutivos CSV y HTML mediante ProcessBuilder (PSP).
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final VulnerabilityService vulnService;
    private final PspConcurrencyAndProcessService pspService;

    public ReportController(
            VulnerabilityService vulnService,
            PspConcurrencyAndProcessService pspService
    ) {
        this.vulnService = vulnService;
        this.pspService = pspService;
    }

    @GetMapping("/export")
    public ResponseEntity<String> exportReport(
            @RequestParam(defaultValue = "CSV") String format,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer providerId
    ) {
        CvssSeverity sevFilter = (severity != null && !severity.isBlank())
                ? CvssSeverity.fromDbValue(severity.trim())
                : null;
        VulnerabilityStatus stFilter = parseStatusFilter(status);

        List<VulnerabilitySummaryDto> items = vulnService.findForExport(sevFilter, stFilter, providerId);

        String reportContent = pspService.generateReportViaOsProcess(format, items);
        boolean isHtml = "HTML".equalsIgnoreCase(format.trim());
        MediaType contentType = isHtml
                ? new MediaType("text", "html", StandardCharsets.UTF_8)
                : new MediaType("text", "csv", StandardCharsets.UTF_8);
        String filename = isHtml ? "vulnfollowup-report.html" : "vulnfollowup-report.csv";

        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(reportContent);
    }

    private static VulnerabilityStatus parseStatusFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if ("PENDIENTE_DE_REMEDIACION".equals(trimmed)) {
            return VulnerabilityStatus.PENDIENTE_DE_REMEDIACION;
        }
        return VulnerabilityStatus.fromDbValue(trimmed);
    }
}
