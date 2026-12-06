package com.vulnfollowup.exception;

/**
 * Excepción de dominio lanzada al fallar un registro concreto durante una importación masiva JSON.
 * Transporta el índice 1-based del elemento, su {@code internalCode} y el campo implicado para
 * construir un informe de rollback claro conservando compatibilidad con {@link IllegalArgumentException}.
 */
public class BatchImportItemException extends IllegalArgumentException {

    private final int itemIndex;
    private final String internalCode;
    private final String field;
    private final String detailMessage;

    public BatchImportItemException(int itemIndex, String internalCode, String field, String detailMessage, Throwable cause) {
        super("Registro #" + itemIndex
                + (internalCode != null && !internalCode.isBlank() ? " (" + internalCode + ")" : "")
                + ": " + detailMessage, cause);
        this.itemIndex = itemIndex;
        this.internalCode = internalCode != null ? internalCode : "UNKNOWN";
        this.field = field != null ? field : "item";
        this.detailMessage = detailMessage != null ? detailMessage : "Error de validación";
    }

    public int getItemIndex() {
        return itemIndex;
    }

    public String getInternalCode() {
        return internalCode;
    }

    public String getField() {
        return field;
    }

    public String getDetailMessage() {
        return detailMessage;
    }
}
