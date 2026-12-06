package com.vulnfollowup.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.vulnfollowup.model.Asset;
import com.vulnfollowup.model.enums.ProviderCriticality;

import jakarta.persistence.criteria.Predicate;

/**
 * Especificaciones JPA dinámicas para filtrado y paginación SQL real sobre {@code assets},
 * aprovechando el índice {@code idx_assets_provider_criticality}.
 */
public final class AssetSpecifications {

    private AssetSpecifications() {
    }

    public static Specification<Asset> withFilters(
            Integer providerId,
            ProviderCriticality criticality,
            String environment,
            String search
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (providerId != null) {
                predicates.add(cb.equal(root.get("provider").get("id"), providerId));
            }
            if (criticality != null) {
                predicates.add(cb.equal(root.get("criticality"), criticality));
            }
            if (environment != null && !environment.isBlank()) {
                predicates.add(cb.equal(root.get("environment"), environment.trim()));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("assetCode")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
