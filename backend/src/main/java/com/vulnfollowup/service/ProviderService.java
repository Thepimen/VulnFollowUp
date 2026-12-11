package com.vulnfollowup.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vulnfollowup.dto.ApiDtos.AssetDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderUpsertRequestDto;
import com.vulnfollowup.dto.ApiDtos.ProviderDoraReportDto;
import com.vulnfollowup.dto.ApiDtos.VulnerabilitySummaryDto;
import com.vulnfollowup.dto.ProviderDoraRiskReportDto;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.exception.DuplicateResourceException;
import com.vulnfollowup.exception.ResourceNotFoundException;
import com.vulnfollowup.model.TicProvider;
import com.vulnfollowup.model.enums.ProviderCriticality;
import com.vulnfollowup.model.enums.VulnerabilityStatus;
import com.vulnfollowup.repository.ProviderRiskJdbcDao;
import com.vulnfollowup.repository.TicProviderRepository;
import com.vulnfollowup.repository.VulnerabilityRepository;

/**
 * Servicio de negocio del módulo SGE / Reglamento UE DORA (Capítulo V) para proveedores TIC.
 * Centraliza la lógica de creación, actualización, cálculo de riesgo JDBC y generación de informes DORA.
 */
@Service
@Transactional(readOnly = true)
public class ProviderService {

    private static final List<VulnerabilityStatus> ACTIVE_STATUSES = List.of(
            VulnerabilityStatus.ABIERTA,
            VulnerabilityStatus.PENDIENTE_DE_REMEDIACION
    );

    private final TicProviderRepository provRepo;
    private final ProviderRiskJdbcDao provDao;
    private final AssetService assetService;
    private final VulnerabilityRepository vulnerabilityRepository;

    public ProviderService(
            TicProviderRepository provRepo,
            ProviderRiskJdbcDao provDao,
            AssetService assetService,
            VulnerabilityRepository vulnerabilityRepository
    ) {
        this.provRepo = provRepo;
        this.provDao = provDao;
        this.assetService = assetService;
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public List<IctProviderDto> listProviders(String criticality, String contractStatus, Boolean atRiskOnly) {
        Map<Integer, ProviderDoraRiskReportDto> riskMap = provDao.findAllProviderRiskReports().stream()
                .collect(Collectors.toMap(ProviderDoraRiskReportDto::providerId, r -> r));

        return provRepo.findAll().stream()
                .map(p -> toProviderDto(p, riskMap.get(p.getId())))
                .filter(dto -> criticality == null || criticality.isBlank()
                        || dto.criticality().getDbValue().equalsIgnoreCase(criticality.trim()))
                .filter(dto -> contractStatus == null || contractStatus.isBlank()
                        || dto.contractStatus().equalsIgnoreCase(contractStatus.trim()))
                .filter(dto -> !Boolean.TRUE.equals(atRiskOnly) || "AT_RISK".equals(dto.doraRiskStatus()))
                .toList();
    }

    @Transactional
    public IctProviderDto createProvider(IctProviderUpsertRequestDto body) {
        String code = body.providerCode().trim();
        String name = body.name().trim();

        if (provRepo.existsByProviderCode(code)) {
            throw new DuplicateResourceException("Ya existe un proveedor TIC con provider_code: " + code);
        }
        if (provRepo.existsByName(name)) {
            throw new DuplicateResourceException("Ya existe un proveedor TIC con nombre: " + name);
        }

        TicProvider entity = new TicProvider();
        applyFields(entity, body, true);
        TicProvider saved = provRepo.saveAndFlush(entity);
        return toProviderDto(saved, null);
    }

    @Transactional
    public IctProviderDto updateProvider(Integer id, IctProviderUpsertRequestDto body) {
        TicProvider entity = provRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el proveedor TIC con id: " + id));

        String code = body.providerCode().trim();
        String name = body.name().trim();
        if (provRepo.existsByProviderCodeAndIdNot(code, id)) {
            throw new DuplicateResourceException("Ya existe otro proveedor TIC con provider_code: " + code);
        }
        if (provRepo.existsByNameAndIdNot(name, id)) {
            throw new DuplicateResourceException("Ya existe otro proveedor TIC con nombre: " + name);
        }

        applyFields(entity, body, false);
        TicProvider saved = provRepo.saveAndFlush(entity);
        ProviderDoraRiskReportDto risk = provDao.findProviderRiskReportById(id).orElse(null);
        return toProviderDto(saved, risk);
    }

    public ProviderDoraReportDto getDoraReport(Integer id) {
        TicProvider provider = provRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el proveedor TIC con id: " + id));
        ProviderDoraRiskReportDto risk = provDao.findProviderRiskReportById(id).orElse(null);
        IctProviderDto providerDto = toProviderDto(provider, risk);

        List<AssetDto> managedAssets = assetService.findByProviderIdWithOpenCounts(id);

        List<VulnerabilitySummaryDto> pendingVulns = vulnerabilityRepository
                .findWithDetailsByProviderIdAndStatusIn(id, ACTIVE_STATUSES).stream()
                .map(VulnerabilityService::toSummaryDto)
                .toList();

        String doraStatus = providerDto.doraRiskStatus();
        String justification = "AT_RISK".equals(doraStatus)
                ? "Proveedor " + provider.getName() + " con revisión " + provider.getReviewDate()
                        + " presenta " + providerDto.activeCriticalHighVulnsCount()
                        + " vulnerabilidad(es) HIGH/CRITICAL activa(s) en activos gestionados."
                : "Proveedor " + provider.getName() + " conforme con DORA Cap. V sin vulnerabilidades HIGH/CRITICAL abiertas.";

        return new ProviderDoraReportDto(
                providerDto,
                OffsetDateTime.now(ZoneOffset.UTC),
                doraStatus,
                justification,
                managedAssets,
                pendingVulns
        );
    }

    public static IctProviderDto toProviderDto(TicProvider p, ProviderDoraRiskReportDto risk) {
        int assetsCount = risk != null ? risk.totalAssets() : p.getAssets().size();
        int activeCriticalHigh = risk != null ? risk.openOrPendingHighCriticalVulns() : 0;
        String doraStatus = activeCriticalHigh > 0 ? "AT_RISK" : "COMPLIANT";
        return new IctProviderDto(
                p.getId(),
                p.getProviderCode(),
                p.getName(),
                p.getProvidedService(),
                p.getCriticality(),
                p.isCriticalThirdParty(),
                p.getContractReference(),
                p.getContractStatus(),
                p.getReviewDate(),
                p.getContactEmail(),
                p.getCountryCode(),
                p.getSlaAvailabilityPct(),
                assetsCount,
                activeCriticalHigh,
                doraStatus
        );
    }

    private static void applyFields(TicProvider target, IctProviderUpsertRequestDto src, boolean isCreate) {
        boolean criticalThirdParty = src.isCriticalThirdParty() != null
                ? src.isCriticalThirdParty()
                : (!isCreate && target.isCriticalThirdParty());

        // Réplica de chk_ict_providers_critical_third_party en 01_schema.sql (DORA)
        if (criticalThirdParty
                && src.criticality() != ProviderCriticality.HIGH
                && src.criticality() != ProviderCriticality.CRITICAL) {
            throw new BusinessRuleViolationException(
                    "Un proveedor tercero crítico DORA (isCriticalThirdParty=true) debe tener criticidad HIGH o CRITICAL");
        }

        target.setProviderCode(src.providerCode().trim());
        target.setName(src.name().trim());
        target.setProvidedService(src.providedService().trim());
        target.setCriticality(src.criticality());
        target.setCriticalThirdParty(criticalThirdParty);
        target.setContractReference(src.contractReference().trim());
        target.setContractStatus(src.contractStatus().trim());
        target.setReviewDate(src.reviewDate());
        target.setContactEmail(src.contactEmail().trim());
        target.setCountryCode(src.countryCode().trim());
        target.setSlaAvailabilityPct(src.slaAvailabilityPct());
    }
}
