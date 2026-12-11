package com.vulnfollowup.exception;

/**
 * Excepción de dominio para violaciones de reglas de negocio o validación de entrada (HTTP 400).
 */
public class BusinessRuleViolationException extends IllegalArgumentException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
