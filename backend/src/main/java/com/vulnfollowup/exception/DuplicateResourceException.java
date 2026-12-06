package com.vulnfollowup.exception;

/**
 * Excepción de dominio para conflictos de unicidad (HTTP 409 Conflict).
 */
public class DuplicateResourceException extends IllegalArgumentException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
