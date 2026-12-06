package com.vulnfollowup.service;

import com.vulnfollowup.exception.CvssCoherenceException;
import com.vulnfollowup.model.enums.CvssSeverity;
import com.vulnfollowup.model.enums.CvssVersion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Validador_CVSS: comprueba que una evaluación CVSS Base (v3.1 o v4.0) es coherente con
 * las mismas reglas que aplican las restricciones CHECK de {@code database/schema/01_schema.sql}.
 *
 * <p>Orden estricto de comprobación:</p>
 * <ol>
 *   <li>Campos obligatorios: versión, vector (no nulo ni en blanco, máx. 180 chars), nota y severidad.</li>
 *   <li>Prefijo del vector {@code CVSS:<versión>/}, sensible a mayúsculas y sin {@code trim}.</li>
 *   <li>Sintaxis completa de métricas base FIRST CVSS v3.1 o v4.0 (idéntica a {@code 01_schema.sql}).</li>
 *   <li>Nota entre 0.0 y 10.0 (ambos incluidos) tras normalizarla a 1 decimal.</li>
 *   <li>Severidad declarada igual a la esperada para la nota según la escala oficial FIRST.</li>
 * </ol>
 */
public final class CvssValidator {

    /** Escala de la columna {@code cvss_score NUMERIC(3,1)}: una única cifra decimal. */
    private static final int SCORE_SCALE = 1;
    private static final int MAX_VECTOR_LENGTH = 180;

    private static final BigDecimal MIN_SCORE = new BigDecimal("0.0");
    private static final BigDecimal MAX_SCORE = new BigDecimal("10.0");

    // Límites superiores (incluidos) de cada tramo de la escala oficial FIRST
    private static final BigDecimal NONE_MAX = new BigDecimal("0.0");
    private static final BigDecimal LOW_MAX = new BigDecimal("3.9");
    private static final BigDecimal MEDIUM_MAX = new BigDecimal("6.9");
    private static final BigDecimal HIGH_MAX = new BigDecimal("8.9");

    // Patrones exactos de métricas Base FIRST (replican chk_vuln_cvss_version_vector_coherence en 01_schema.sql)
    private static final Pattern CVSS_31_VECTOR_PATTERN = Pattern.compile(
            "^CVSS:3\\.1/AV:[NALP]/AC:[LH]/PR:[NLH]/UI:[NR]/S:[UC]/C:[NLH]/I:[NLH]/A:[NLH]$"
    );
    private static final Pattern CVSS_40_VECTOR_PATTERN = Pattern.compile(
            "^CVSS:4\\.0/AV:[NALP]/AC:[LH]/AT:[NP]/PR:[NLH]/UI:[NPA]/VC:[NLH]/VI:[NLH]/VA:[NLH]/SC:[NLH]/SI:[NLH]/SA:[NLH]$"
    );

    private CvssValidator() {
    }

    public static BigDecimal normalizeScore(BigDecimal score) {
        if (score == null) {
            throw requiredField("cvss_score");
        }
        return score.setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    public static CvssSeverity expectedSeverity(BigDecimal score) {
        BigDecimal normalized = normalizeScore(score);
        checkRange(score, normalized);

        if (normalized.compareTo(NONE_MAX) <= 0) {
            return CvssSeverity.NONE;
        }
        if (normalized.compareTo(LOW_MAX) <= 0) {
            return CvssSeverity.LOW;
        }
        if (normalized.compareTo(MEDIUM_MAX) <= 0) {
            return CvssSeverity.MEDIUM;
        }
        if (normalized.compareTo(HIGH_MAX) <= 0) {
            return CvssSeverity.HIGH;
        }
        return CvssSeverity.CRITICAL;
    }

    public static void validate(CvssVersion version, String vector, BigDecimal score, CvssSeverity severity) {
        // 1. Campos obligatorios
        if (version == null) {
            throw requiredField("cvss_version");
        }
        if (vector == null || vector.isBlank()) {
            throw requiredField("cvss_vector");
        }
        if (score == null) {
            throw requiredField("cvss_score");
        }
        if (severity == null) {
            throw requiredField("severity");
        }
        if (vector.length() > MAX_VECTOR_LENGTH) {
            throw new CvssCoherenceException(
                    "Incoherencia CVSS: el vector supera la longitud máxima de " + MAX_VECTOR_LENGTH + " caracteres");
        }

        // 2. Prefijo del vector, sensible a mayúsculas y sin trim
        String declaredVersion = version.getDbValue();
        String expectedPrefix = "CVSS:" + declaredVersion + "/";
        if (!vector.startsWith(expectedPrefix)) {
            throw new CvssCoherenceException(
                    "Incoherencia CVSS: la versión declarada es " + declaredVersion
                            + " pero el vector no empieza por '" + expectedPrefix
                            + "' (recibido: " + vector + ")");
        }

        // 3. Sintaxis completa de métricas Base FIRST v3.1 / v4.0 (coherente con 01_schema.sql)
        Pattern expectedPattern = (version == CvssVersion.V3_1) ? CVSS_31_VECTOR_PATTERN : CVSS_40_VECTOR_PATTERN;
        if (!expectedPattern.matcher(vector).matches()) {
            throw new CvssCoherenceException(
                    "Incoherencia CVSS: el vector no cumple la sintaxis oficial FIRST CVSS Base "
                            + declaredVersion + " (recibido: " + vector + ")");
        }

        // 4. Rango de la nota tras normalizar
        BigDecimal normalized = normalizeScore(score);
        checkRange(score, normalized);

        // 5. Coherencia nota/severidad
        CvssSeverity expected = expectedSeverity(normalized);
        if (severity != expected) {
            throw new CvssCoherenceException(
                    "Incoherencia CVSS: una nota de " + normalized.toPlainString()
                            + " corresponde a severidad " + expected.getDbValue()
                            + ", pero se declaró " + severity.getDbValue());
        }
    }

    private static void checkRange(BigDecimal original, BigDecimal normalized) {
        if (normalized.compareTo(MIN_SCORE) < 0 || normalized.compareTo(MAX_SCORE) > 0) {
            throw new CvssCoherenceException(
                    "Puntuación CVSS fuera del rango 0.0 a 10.0: " + original.toPlainString());
        }
    }

    private static CvssCoherenceException requiredField(String field) {
        return new CvssCoherenceException(
                "El campo " + field + " de la evaluación CVSS es obligatorio");
    }
}
