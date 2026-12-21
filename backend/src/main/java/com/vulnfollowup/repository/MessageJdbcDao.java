package com.vulnfollowup.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.stereotype.Component;

import com.vulnfollowup.dto.ApiDtos.MessageItemDto;
import com.vulnfollowup.dto.ApiDtos.MessageThreadDetailDto;
import com.vulnfollowup.dto.ApiDtos.MessageThreadSummaryDto;
import com.vulnfollowup.dto.ApiDtos.RemediationCommentDto;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.exception.ResourceNotFoundException;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.UserRole;

/**
 * DAO JDBC puro para la mensajería persistida sobre la tabla oficial
 * {@code remediation_comments} del esquema PostgreSQL (sin modificar {@code 01_schema.sql}).
 */
@Component
public class MessageJdbcDao {

    private final DataSource dataSource;

    public MessageJdbcDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<MessageThreadSummaryDto> findAllThreads(String search) {
        String term = search != null && !search.isBlank() ? search.trim().toLowerCase() : null;

        String sql = """
                SELECT
                    v.id AS vulnerability_id,
                    v.internal_code,
                    v.cve_id,
                    v.title,
                    v.severity,
                    v.cvss_score,
                    v.status,
                    COUNT(rc.id) AS message_count,
                    (SELECT rc2.comment_text
                       FROM remediation_comments rc2
                      WHERE rc2.vulnerability_id = v.id
                      ORDER BY rc2.created_at DESC, rc2.id DESC
                      LIMIT 1) AS last_message_preview,
                    (SELECT u2.username
                       FROM remediation_comments rc2
                       JOIN users u2 ON u2.id = rc2.user_id
                      WHERE rc2.vulnerability_id = v.id
                      ORDER BY rc2.created_at DESC, rc2.id DESC
                      LIMIT 1) AS last_sender_username,
                    MAX(rc.created_at) AS last_message_at
                FROM remediation_comments rc
                JOIN vulnerabilities v ON v.id = rc.vulnerability_id
                GROUP BY v.id, v.internal_code, v.cve_id, v.title, v.severity, v.cvss_score, v.status
                ORDER BY last_message_at DESC, v.id DESC
                """;

        List<MessageThreadSummaryDto> threads = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                MessageThreadSummaryDto dto = mapThreadSummary(rs);
                if (term == null || matchesSearch(dto, term)) {
                    threads.add(dto);
                }
            }
            return threads;
        } catch (SQLException e) {
            throw new IllegalStateException("Error JDBC al listar hilos de mensajes: " + e.getMessage(), e);
        }
    }

    public MessageThreadDetailDto findThreadDetail(Integer vulnerabilityId) {
        if (vulnerabilityId == null) {
            throw new ResourceNotFoundException("No se encontró la vulnerabilidad con id: null");
        }

        MessageThreadSummaryDto header = findThreadHeaderByVulnerabilityId(vulnerabilityId);
        List<MessageItemDto> messages = findMessagesByVulnerabilityId(vulnerabilityId);

        String lastPreview = null;
        String lastSender = null;
        OffsetDateTime lastAt = null;
        if (!messages.isEmpty()) {
            MessageItemDto last = messages.get(messages.size() - 1);
            lastPreview = truncatePreview(last.body());
            lastSender = last.senderUsername();
            lastAt = last.createdAt();
        }

        MessageThreadSummaryDto summary = new MessageThreadSummaryDto(
                header.vulnerabilityId(),
                header.internalCode(),
                header.cveId(),
                header.vulnerabilityTitle(),
                header.severity(),
                header.cvssScore(),
                header.status(),
                messages.size(),
                lastPreview,
                lastSender,
                lastAt
        );
        return new MessageThreadDetailDto(summary, messages);
    }

    public MessageThreadSummaryDto findThreadSummaryByVulnerabilityId(Integer vulnerabilityId) {
        return findThreadDetail(vulnerabilityId).thread();
    }

    public MessageItemDto insertMessage(Integer vulnerabilityId, Integer userId, String body, String evidenceUrl) {
        if (vulnerabilityId == null) {
            throw new BusinessRuleViolationException("El id de vulnerabilidad es obligatorio");
        }
        if (userId == null) {
            throw new BusinessRuleViolationException("El id de usuario emisor es obligatorio");
        }
        if (body == null || body.isBlank()) {
            throw new BusinessRuleViolationException("El contenido del mensaje es obligatorio");
        }

        // Verify vulnerability exists (throws 404 via GlobalExceptionHandler if missing)
        MessageThreadSummaryDto header = findThreadHeaderByVulnerabilityId(vulnerabilityId);

        String trimmedBody = body.trim();
        String normalizedEvidence = (evidenceUrl != null && !evidenceUrl.isBlank()) ? evidenceUrl.trim() : null;

        String insertSql = """
                INSERT INTO remediation_comments (vulnerability_id, user_id, comment_text, evidence_url)
                VALUES (?, ?, ?, ?)
                RETURNING id, created_at
                """;

        try (Connection conn = dataSource.getConnection()) {
            Integer generatedId;
            OffsetDateTime createdAt;
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, vulnerabilityId);
                ps.setInt(2, userId);
                ps.setString(3, trimmedBody);
                ps.setString(4, normalizedEvidence);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("No se pudo insertar el mensaje en remediation_comments");
                    }
                    generatedId = rs.getInt("id");
                    createdAt = toUtcOffsetDateTime(rs.getObject("created_at", OffsetDateTime.class));
                }
            }

            Map<String, Object> sender = findUserBrief(conn, userId);
            String senderUsername = (String) sender.getOrDefault("username", "usuario");
            String senderFullName = (String) sender.getOrDefault("fullName", senderUsername);
            UserRole senderRole = (UserRole) sender.getOrDefault("role", UserRole.VIEWER);

            return new MessageItemDto(
                    generatedId,
                    header.vulnerabilityId(),
                    header.internalCode(),
                    header.cveId(),
                    userId,
                    senderUsername,
                    senderFullName,
                    senderRole,
                    trimmedBody,
                    normalizedEvidence,
                    createdAt
            );
        } catch (SQLException e) {
            throw new IllegalStateException("Error JDBC al persistir mensaje en remediation_comments: " + e.getMessage(), e);
        }
    }

    public List<RemediationCommentDto> findRemediationCommentsForVulnerability(Integer vulnerabilityId) {
        if (vulnerabilityId == null) {
            return List.of();
        }
        String sql = """
                SELECT
                    rc.id,
                    rc.vulnerability_id,
                    rc.user_id,
                    u.username,
                    rc.comment_text,
                    rc.evidence_url,
                    rc.created_at
                FROM remediation_comments rc
                JOIN users u ON u.id = rc.user_id
                WHERE rc.vulnerability_id = ?
                ORDER BY rc.created_at ASC, rc.id ASC
                """;

        List<RemediationCommentDto> comments = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vulnerabilityId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    comments.add(new RemediationCommentDto(
                            rs.getInt("id"),
                            rs.getInt("vulnerability_id"),
                            rs.getInt("user_id"),
                            rs.getString("username"),
                            rs.getString("comment_text"),
                            rs.getString("evidence_url"),
                            toUtcOffsetDateTime(rs.getObject("created_at", OffsetDateTime.class))
                    ));
                }
            }
            return comments;
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error JDBC al cargar comentarios de remediación para vulnerabilidad " + vulnerabilityId, e);
        }
    }

    private MessageThreadSummaryDto findThreadHeaderByVulnerabilityId(Integer vulnerabilityId) {
        String sql = """
                SELECT id, internal_code, cve_id, title, severity, cvss_score, status
                FROM vulnerabilities
                WHERE id = ?
                """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vulnerabilityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ResourceNotFoundException("No se encontró la vulnerabilidad con id: " + vulnerabilityId);
                }
                BigDecimal score = rs.getBigDecimal("cvss_score");
                return new MessageThreadSummaryDto(
                        rs.getInt("id"),
                        rs.getString("internal_code"),
                        rs.getString("cve_id"),
                        rs.getString("title"),
                        CvssSeverity.fromDbValue(rs.getString("severity")),
                        score != null ? score : BigDecimal.ZERO,
                        rs.getString("status"),
                        0,
                        null,
                        null,
                        null
                );
            }
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error JDBC al consultar cabecera de vulnerabilidad " + vulnerabilityId, e);
        }
    }

    private List<MessageItemDto> findMessagesByVulnerabilityId(Integer vulnerabilityId) {
        String sql = """
                SELECT
                    rc.id,
                    rc.vulnerability_id,
                    v.internal_code,
                    v.cve_id,
                    rc.user_id,
                    u.username,
                    u.full_name,
                    u.role,
                    rc.comment_text,
                    rc.evidence_url,
                    rc.created_at
                FROM remediation_comments rc
                JOIN vulnerabilities v ON v.id = rc.vulnerability_id
                JOIN users u ON u.id = rc.user_id
                WHERE rc.vulnerability_id = ?
                ORDER BY rc.created_at ASC, rc.id ASC
                """;

        List<MessageItemDto> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vulnerabilityId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new MessageItemDto(
                            rs.getInt("id"),
                            rs.getInt("vulnerability_id"),
                            rs.getString("internal_code"),
                            rs.getString("cve_id"),
                            rs.getInt("user_id"),
                            rs.getString("username"),
                            rs.getString("full_name"),
                            UserRole.fromDbValue(rs.getString("role")),
                            rs.getString("comment_text"),
                            rs.getString("evidence_url"),
                            toUtcOffsetDateTime(rs.getObject("created_at", OffsetDateTime.class))
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error JDBC al leer mensajes de la vulnerabilidad " + vulnerabilityId, e);
        }
    }

    private Map<String, Object> findUserBrief(Connection conn, Integer userId) throws SQLException {
        String sql = "SELECT username, full_name, role FROM users WHERE id = ?";
        Map<String, Object> out = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    out.put("username", rs.getString("username"));
                    out.put("fullName", rs.getString("full_name"));
                    out.put("role", UserRole.fromDbValue(rs.getString("role")));
                }
            }
        }
        return out;
    }

    private static MessageThreadSummaryDto mapThreadSummary(ResultSet rs) throws SQLException {
        BigDecimal score = rs.getBigDecimal("cvss_score");
        String rawPreview = rs.getString("last_message_preview");
        return new MessageThreadSummaryDto(
                rs.getInt("vulnerability_id"),
                rs.getString("internal_code"),
                rs.getString("cve_id"),
                rs.getString("title"),
                CvssSeverity.fromDbValue(rs.getString("severity")),
                score != null ? score : BigDecimal.ZERO,
                rs.getString("status"),
                rs.getInt("message_count"),
                truncatePreview(rawPreview),
                rs.getString("last_sender_username"),
                toUtcOffsetDateTime(rs.getObject("last_message_at", OffsetDateTime.class))
        );
    }

    private static boolean matchesSearch(MessageThreadSummaryDto dto, String term) {
        return (dto.internalCode() != null && dto.internalCode().toLowerCase().contains(term))
                || (dto.cveId() != null && dto.cveId().toLowerCase().contains(term))
                || (dto.vulnerabilityTitle() != null && dto.vulnerabilityTitle().toLowerCase().contains(term))
                || (dto.lastMessagePreview() != null && dto.lastMessagePreview().toLowerCase().contains(term));
    }

    private static String truncatePreview(String text) {
        if (text == null) {
            return null;
        }
        String clean = text.trim();
        return clean.length() > 140 ? clean.substring(0, 137) + "..." : clean;
    }

    private static OffsetDateTime toUtcOffsetDateTime(OffsetDateTime value) {
        return value != null ? value.withOffsetSameInstant(ZoneOffset.UTC) : OffsetDateTime.now(ZoneOffset.UTC);
    }
}
