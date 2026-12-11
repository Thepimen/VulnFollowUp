package com.vulnfollowup.model;

import java.time.OffsetDateTime;
import java.util.Objects;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Comentario técnico de seguimiento y evidencia de mitigación de una vulnerabilidad.
 * Mapea exactamente la tabla {@code remediation_comments} de {@code database/schema/01_schema.sql}.
 */
@Entity
@Table(name = "remediation_comments")
public class RemediationComment {

    public static final int EVIDENCE_URL_MAX_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vulnerability_id", nullable = false)
    private Vulnerability vulnerability;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "comment_text", columnDefinition = "text", nullable = false)
    private String commentText;

    @Column(name = "evidence_url", length = EVIDENCE_URL_MAX_LENGTH)
    private String evidenceUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected RemediationComment() {
    }

    public RemediationComment(Vulnerability vulnerability, User user, String commentText, String evidenceUrl) {
        this.vulnerability = vulnerability;
        this.user = user;
        this.commentText = commentText;
        this.evidenceUrl = evidenceUrl;
    }

    public Integer getId() {
        return id;
    }

    public Vulnerability getVulnerability() {
        return vulnerability;
    }

    public User getUser() {
        return user;
    }

    public String getCommentText() {
        return commentText;
    }

    public String getEvidenceUrl() {
        return evidenceUrl;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RemediationComment that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
