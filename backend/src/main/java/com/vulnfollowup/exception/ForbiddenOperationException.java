package com.vulnfollowup.exception;

/**
 * Excepción de dominio para operaciones denegadas por rol RBAC (HTTP 403 Forbidden).
 */
public class ForbiddenOperationException extends SecurityException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
