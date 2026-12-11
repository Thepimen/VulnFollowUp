package com.vulnfollowup.exception;

/**
 * Excepción de dominio para transiciones no permitidas en la máquina de estados (HTTP 409).
 */
public class InvalidStateTransitionException extends IllegalStateException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
