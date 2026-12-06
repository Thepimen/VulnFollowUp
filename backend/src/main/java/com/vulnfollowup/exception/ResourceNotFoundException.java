package com.vulnfollowup.exception;

/**
 * Excepción de dominio para recursos no encontrados (HTTP 404).
 * Extiende {@link IllegalArgumentException} para mantener compatibilidad con pruebas existentes.
 */
public class ResourceNotFoundException extends IllegalArgumentException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
