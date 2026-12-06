package com.vulnfollowup.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vulnfollowup.dto.ApiDtos.DashboardSummaryResponseDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderDto;
import com.vulnfollowup.dto.ProviderDoraRiskReportDto;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.VulnerabilityStatus;
import com.vulnfollowup.repository.ProviderRiskJdbcDao;
import com.vulnfollowup.repository.TicProviderRepository;
import com.vulnfollowup.repository.VulnerabilityRepository;

/**
 * Servicio de agregación ejecutiva del dashboard (Green Software: utiliza consultas
 * SQL {@code GROUP BY} y el DAO JDBC de riesgo DORA en lugar de volcar toda la tabla en memoria).
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final VulnerabilityRepository vulnerabilityRepository;
    private final TicProviderRepository provRepo;
    private final ProviderRiskJdbcDao provDao;

    public DashboardService(
            VulnerabilityRepository vulnerabilityRepository,
            TicProviderRepository provRepo,
            ProviderRiskJdbcDao provDao
    ) {
        this.vulnerabilityRepository = vulnerabilityRepository;
        this.provRepo = provRepo;
        this.provDao = provDao;
    }

    public DashboardSummaryResponseDto getSummary() {
        Map<String, Long> bySeverity = new LinkedHashMap<>();
        for (CvssSeverity sev : CvssSeverity.values()) {
            bySeverity.put(sev.getDbValue(), 0L);
        }

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (VulnerabilityStatus st : VulnerabilityStatus.values()) {
            byStatus.put(st.getDbValue(), 0L);
        }

        long totalVulnerabilities = 0L;
        List<Object[]> sevRows = vulnerabilityRepository.countGroupedBySeverity();
        if (sevRows != null) {
            for (Object[] row : sevRows) {
                if (row != null && row.length >= 2 && row[0] instanceof CvssSeverity sev && row[1] instanceof Number cnt) {
                    long value = cnt.longValue();
                    bySeverity.put(sev.getDbValue(), value);
                    totalVulnerabilities += value;
                }
            }
        }

        List<Object[]> statusRows = vulnerabilityRepository.countGroupedByStatus();
        if (statusRows != null) {
            for (Object[] row : statusRows) {
                if (row != null && row.length >= 2 && row[0] instanceof VulnerabilityStatus st && row[1] instanceof Number cnt) {
                    byStatus.put(st.getDbValue(), cnt.longValue());
                }
            }
        }

        long openAndPending = byStatus.getOrDefault(VulnerabilityStatus.ABIERTA.getDbValue(), 0L)
                + byStatus.getOrDefault(VulnerabilityStatus.PENDIENTE_DE_REMEDIACION.getDbValue(), 0L);
        long criticalOpen = vulnerabilityRepository.countCriticalOpenOrPending();

        Map<Integer, ProviderDoraRiskReportDto> riskByProvId = provDao.findAllProviderRiskReports().stream()
                .collect(Collectors.toMap(ProviderDoraRiskReportDto::providerId, r -> r));

        List<IctProviderDto> atRisk = provRepo.findAll().stream()
                .map(p -> ProviderService.toProviderDto(p, riskByProvId.get(p.getId())))
                .filter(dto -> "AT_RISK".equals(dto.doraRiskStatus()))
                .toList();

        return new DashboardSummaryResponseDto(
                totalVulnerabilities,
                openAndPending,
                criticalOpen,
                atRisk.size(),
                bySeverity,
                byStatus,
                atRisk
        );
    }
}
