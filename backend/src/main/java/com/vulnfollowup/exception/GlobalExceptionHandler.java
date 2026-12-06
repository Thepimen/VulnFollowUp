package com.vulnfollowup.exception;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.vulnfollowup.dto.ApiDtos.ApiErrorResponseDto;
import com.vulnfollowup.dto.ApiDtos.FieldIssueDto;
import com.vulnfollowup.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Manejador global de excepciones de la API REST que traduce excepciones tipadas de dominio,
 * integridad de BD, concurrencia optimista y seguridad RBAC al contrato de error JSON homogéneo,
 * sin exponer stack traces ni detalles SQL internos.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponseDto> handleInvalidCredentials(
            InvalidCredentialsException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                safeMessage(ex.getMessage(), AuthService.INVALID_CREDENTIALS),
                request,
                List.of()
        );
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponseDto> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "RESOURCE_NOT_FOUND",
                safeMessage(ex.getMessage(), "Recurso no encontrado"),
                request,
                List.of()
        );
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponseDto> handleDuplicate(
            DuplicateResourceException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.CONFLICT,
                "DUPLICATE_RESOURCE",
                safeMessage(ex.getMessage(), "El recurso ya existe"),
                request,
                List.of()
        );
    }

    @ExceptionHandler(CvssCoherenceException.class)
    public ResponseEntity<ApiErrorResponseDto> handleCvssCoherence(
            CvssCoherenceException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "CVSS_COHERENCE_VIOLATION",
                safeMessage(ex.getMessage(), "Incoherencia en la evaluación CVSS"),
                request,
                List.of()
        );
    }

    @ExceptionHandler(BusinessRuleViolationException.class)
    public ResponseEntity<ApiErrorResponseDto> handleBusinessRuleViolation(
            BusinessRuleViolationException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                safeMessage(ex.getMessage(), "Regla de negocio incumplida"),
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<ApiErrorResponseDto> handleInvalidStateTransition(
            InvalidStateTransitionException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.CONFLICT,
                "INVALID_STATE_TRANSITION",
                safeMessage(ex.getMessage(), "Transición de estado no permitida"),
                request,
                List.of()
        );
    }

    @ExceptionHandler({ForbiddenOperationException.class, SecurityException.class, AccessDeniedException.class})
    public ResponseEntity<ApiErrorResponseDto> handleForbidden(
            RuntimeException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "FORBIDDEN_ROLE",
                safeMessage(ex.getMessage(), "Acceso denegado"),
                request,
                List.of()
        );
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponseDto> handleOptimisticLock(
            ObjectOptimisticLockingFailureException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.CONFLICT,
                "OPTIMISTIC_LOCK_CONFLICT",
                "Conflicto de concurrencia optimista: el registro fue modificado por otro usuario",
                request,
                List.of()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponseDto> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {
        String sqlState = extractSqlState(ex);
        String lowered = ex.getMostSpecificCause() != null && ex.getMostSpecificCause().getMessage() != null
                ? ex.getMostSpecificCause().getMessage().toLowerCase(Locale.ROOT)
                : "";

        if ("23505".equals(sqlState) || lowered.contains("duplicate key") || lowered.contains("unique constraint")) {
            return buildResponse(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_RESOURCE",
                    "Conflicto de integridad: ya existe un registro con el mismo identificador único",
                    request,
                    List.of()
            );
        }
        if ("23503".equals(sqlState) || lowered.contains("foreign key")) {
            return buildResponse(
                    HttpStatus.CONFLICT,
                    "DATA_INTEGRITY_CONFLICT",
                    "Operación bloqueada por integridad referencial con registros relacionados",
                    request,
                    List.of()
            );
        }
        if ("23514".equals(sqlState) || "23502".equals(sqlState)
                || lowered.contains("check constraint") || lowered.contains("not-null")) {
            return buildResponse(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_ERROR",
                    "Los datos enviados incumplen una restricción de validación del esquema",
                    request,
                    List.of()
            );
        }
        LOGGER.warn("Violación de integridad de datos en {}: sqlState={}", request.getRequestURI(), sqlState);
        return buildResponse(
                HttpStatus.CONFLICT,
                "DATA_INTEGRITY_CONFLICT",
                "La operación no pudo completarse por una restricción de integridad de datos",
                request,
                List.of()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponseDto> handleValidationErrors(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        List<FieldIssueDto> details = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toFieldIssue)
                .toList();
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "La validación de los parámetros de entrada ha fallado",
                request,
                details
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponseDto> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {
        String paramName = ex.getName() != null ? ex.getName() : "parámetro";
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Tipo de dato inválido para el parámetro '" + paramName + "'",
                request,
                List.of(new FieldIssueDto(paramName, "Formato o tipo de dato incompatible"))
        );
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponseDto> handleMissingParam(
            MissingServletRequestParameterException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Falta el parámetro obligatorio '" + ex.getParameterName() + "'",
                request,
                List.of(new FieldIssueDto(ex.getParameterName(), "Parámetro obligatorio ausente"))
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponseDto> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                "METHOD_NOT_ALLOWED",
                "Método HTTP no permitido para este endpoint: " + ex.getMethod(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponseDto> handleUnreadableBody(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Cuerpo JSON malformado o tipos de datos incompatibles",
                request,
                List.of()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponseDto> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request
    ) {
        String message = safeMessage(ex.getMessage(), "Solicitud inválida");
        if (AuthService.INVALID_CREDENTIALS.equals(message)) {
            return buildResponse(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message, request, List.of());
        }
        return buildResponse(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request, List.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponseDto> handleIllegalState(
            IllegalStateException ex,
            HttpServletRequest request
    ) {
        LOGGER.error("Error de estado interno en {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_SERVER_ERROR",
                "No se pudo completar la operación interna solicitada",
                request,
                List.of()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponseDto> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request
    ) {
        LOGGER.error("Error inesperado no controlado en {}", request.getRequestURI(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_SERVER_ERROR",
                "Se ha producido un error interno inesperado",
                request,
                List.of()
        );
    }

    private static String extractSqlState(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlEx && sqlEx.getSQLState() != null) {
                return sqlEx.getSQLState();
            }
            current = current.getCause();
        }
        return null;
    }

    private static String safeMessage(String candidate, String fallback) {
        return (candidate != null && !candidate.isBlank()) ? candidate : fallback;
    }

    private static FieldIssueDto toFieldIssue(FieldError error) {
        return new FieldIssueDto(
                error.getField(),
                error.getDefaultMessage() != null ? error.getDefaultMessage() : "Valor inválido"
        );
    }

    private static ResponseEntity<ApiErrorResponseDto> buildResponse(
            HttpStatus status,
            String code,
            String message,
            HttpServletRequest request,
            List<FieldIssueDto> details
    ) {
        ApiErrorResponseDto body = new ApiErrorResponseDto(
                OffsetDateTime.now(ZoneOffset.UTC),
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                request.getRequestURI(),
                details
        );
        return ResponseEntity.status(status).body(body);
    }
}
