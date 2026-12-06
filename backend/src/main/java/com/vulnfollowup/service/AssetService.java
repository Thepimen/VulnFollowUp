package com.vulnfollowup.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vulnfollowup.dto.ApiDtos.AssetCreateRequestDto;
import com.vulnfollowup.dto.ApiDtos.AssetDto;
import com.vulnfollowup.dto.ApiDtos.PaginatedResponseDto;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.exception.DuplicateResourceException;
import com.vulnfollowup.exception.ResourceNotFoundException;
import com.vulnfollowup.model.Asset;
import com.vulnfollowup.model.TicProvider;
import com.vulnfollowup.model.enums.ProviderCriticality;
import com.vulnfollowup.repository.AssetRepository;
import com.vulnfollowup.repository.AssetSpecifications;
import com.vulnfollowup.repository.TicProviderRepository;
import com.vulnfollowup.repository.VulnerabilityAssetRepository;

/**
 * Servicio de negocio para el inventario de activos tecnológicos.
 * Aplica filtrado y paginación SQL real ({@link Specification} + {@link Pageable}),
 * precarga de proveedor TIC ({@code @EntityGraph}) y cálculo agregado de vulnerabilidades
 * abiertas por activo sin consultas N+1.
 */
@Service
@Transactional(readOnly = true)
public class AssetService {

    private final AssetRepository assetRepository;
    private final TicProviderRepository ticProviderRepository;
    private final VulnerabilityAssetRepository vulnerabilityAssetRepository;

    public AssetService(
            AssetRepository assetRepository,
            TicProviderRepository ticProviderRepository,
            VulnerabilityAssetRepository vulnerabilityAssetRepository
    ) {
        this.assetRepository = assetRepository;
        this.ticProviderRepository = ticProviderRepository;
        this.vulnerabilityAssetRepository = vulnerabilityAssetRepository;
    }

    public PaginatedResponseDto<AssetDto> listAssets(
            Integer providerId,
            String criticality,
            String environment,
            String search,
            int page,
            int size
    ) {
        if (page < 0) {
            throw new BusinessRuleViolationException("El parámetro page no puede ser negativo");
        }
        if (size < 1 || size > 100) {
            throw new BusinessRuleViolationException("El parámetro size debe estar entre 1 y 100");
        }

        ProviderCriticality criticalityFilter = (criticality != null && !criticality.isBlank())
                ? ProviderCriticality.fromDbValue(criticality.trim())
                : null;

        Specification<Asset> spec = AssetSpecifications.withFilters(
                providerId, criticalityFilter, environment, search);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));

        Page<Asset> assetPage = assetRepository.findAll(spec, pageable);
        List<AssetDto> content = mapAssetsWithOpenCounts(assetPage.getContent());

        return new PaginatedResponseDto<>(
                content,
                assetPage.getNumber(),
                assetPage.getSize(),
                assetPage.getTotalElements(),
                assetPage.getTotalPages(),
                assetPage.isLast()
        );
    }

    @Transactional
    public AssetDto createAsset(AssetCreateRequestDto request) {
        String code = request.assetCode().trim();
        String name = request.name().trim();

        if (assetRepository.existsByAssetCode(code)) {
            throw new DuplicateResourceException("Ya existe un activo con asset_code: " + code);
        }
        if (assetRepository.existsByName(name)) {
            throw new DuplicateResourceException("Ya existe un activo con nombre: " + name);
        }

        TicProvider provider = ticProviderRepository.findById(request.providerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el proveedor TIC con id: " + request.providerId()));

        Asset asset = new Asset(
                code,
                name,
                request.assetType().trim(),
                request.criticality(),
                request.ownerDepartment().trim(),
                provider
        );
        asset.setEnvironment(request.environment().trim());
        asset.setIpAddress(request.ipAddress());
        asset.setOperatingSystem(request.operatingSystem());

        Asset saved = assetRepository.saveAndFlush(asset);
        return toAssetDto(saved, 0L);
    }

    public List<AssetDto> findByProviderIdWithOpenCounts(Integer providerId) {
        List<Asset> assets = assetRepository.findByProviderIdOrderByIdAsc(providerId);
        return mapAssetsWithOpenCounts(assets);
    }

    /**
     * Mapea una colección de activos a DTO calculando {@code openVulnerabilitiesCount}
     * real mediante una única consulta agregada SQL {@code GROUP BY} (0 consultas N+1).
     */
    public List<AssetDto> mapAssetsWithOpenCounts(Collection<Asset> assets) {
        if (assets == null || assets.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = assets.stream()
                .map(Asset::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Integer, Long> openCounts = new HashMap<>();
        if (!ids.isEmpty()) {
            List<Object[]> rows = vulnerabilityAssetRepository.countOpenVulnerabilitiesByAssetIds(ids);
            if (rows != null) {
                for (Object[] row : rows) {
                    if (row != null && row.length >= 2 && row[0] instanceof Number assetId && row[1] instanceof Number count) {
                        openCounts.put(assetId.intValue(), count.longValue());
                    }
                }
            }
        }

        return assets.stream()
                .map(a -> toAssetDto(a, a.getId() != null ? openCounts.getOrDefault(a.getId(), 0L) : 0L))
                .toList();
    }

    public static AssetDto toAssetDto(Asset a, long openVulnerabilitiesCount) {
        return new AssetDto(
                a.getId(),
                a.getAssetCode(),
                a.getName(),
                a.getAssetType(),
                a.getCriticality(),
                a.getEnvironment(),
                a.getOwnerDepartment(),
                a.getIpAddress(),
                a.getOperatingSystem(),
                a.getStatus(),
                a.getProvider() != null ? a.getProvider().getId() : null,
                a.getProvider() != null ? a.getProvider().getName() : null,
                openVulnerabilitiesCount
        );
    }
}
