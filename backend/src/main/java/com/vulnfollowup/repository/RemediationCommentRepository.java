package com.vulnfollowup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.vulnfollowup.model.RemediationComment;

/**
 * Repositorio JPA para los comentarios técnicos y evidencias de remediación
 * (tabla {@code remediation_comments}).
 */
@Repository
public interface RemediationCommentRepository extends JpaRepository<RemediationComment, Integer> {

    // Carga comentarios en orden cronológico precargando autor y vulnerabilidad (evita N+1 y LIE)
    @EntityGraph(attributePaths = {"user", "vulnerability"})
    List<RemediationComment> findByVulnerabilityIdOrderByCreatedAtAscIdAsc(Integer vulnerabilityId);
}
