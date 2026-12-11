package com.vulnfollowup.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.vulnfollowup.model.Asset;

/**
 * Repositorio JPA con soporte de paginación y filtrado SQL dinámico ({@link JpaSpecificationExecutor})
 * y precarga de proveedor TIC ({@code @EntityGraph}) para eliminar consultas N+1.
 */
@Repository
public interface AssetRepository extends JpaRepository<Asset, Integer>, JpaSpecificationExecutor<Asset> {

    @Override
    @EntityGraph(attributePaths = "provider")
    Page<Asset> findAll(Specification<Asset> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "provider")
    List<Asset> findAllById(Iterable<Integer> ids);

    @EntityGraph(attributePaths = "provider")
    List<Asset> findByProviderIdOrderByIdAsc(Integer providerId);

    boolean existsByAssetCode(String assetCode);

    boolean existsByName(String name);

    // Cuenta los activos que dependen de un proveedor TIC concreto (resuelve provider.id)
    long countByProviderId(Integer providerId);

    // Filtra los activos por entorno (ej: PRODUCTION, STAGING...)
    List<Asset> findByEnvironment(String environment);
}
