package com.vulnfollowup.exception;

/**
 * Excepción de dominio para fallos de autenticación o credenciales inválidas (HTTP 401).
 */
public class InvalidCredentialsException extends IllegalArgumentException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
