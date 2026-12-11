package com.vulnfollowup.exception;

/**
 * Excepción de dominio para incumplimientos de coherencia CVSS Base v3.1/v4.0 (HTTP 400).
 */
public class CvssCoherenceException extends IllegalArgumentException {

    public CvssCoherenceException(String message) {
        super(message);
    }
}
