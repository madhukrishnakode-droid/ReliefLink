package com.relieflink.exception;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                GlobalExceptionHandler.class
            );

    // 404 - Resource not found
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>>
            handleResourceNotFound(
                ResourceNotFoundException ex) {

        return buildResponse(
            HttpStatus.NOT_FOUND,
            ex.getMessage()
        );
    }

    // Business rule violations
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>>
            handleBusinessException(
                BusinessException ex) {

        return buildResponse(
            ex.getStatus(),
            ex.getMessage()
        );
    }

    // 400 - DTO validation errors
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>>
            handleValidationException(
                MethodArgumentNotValidException ex) {

        Map<String, String> fieldErrors =
                new LinkedHashMap<>();

        ex.getBindingResult()
            .getFieldErrors()
            .forEach(error ->
                fieldErrors.put(
                    error.getField(),
                    error.getDefaultMessage()
                )
            );

        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("timestamp", LocalDateTime.now());
        response.put("status", 400);
        response.put("error", "Bad Request");
        response.put("message", "Validation failed");
        response.put("fieldErrors", fieldErrors);

        return ResponseEntity
                .badRequest()
                .body(response);
    }

    // 400 - Invalid JSON or enum value
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>>
            handleInvalidJson(
                HttpMessageNotReadableException ex) {

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Invalid request body or unsupported field value"
        );
    }

    // 400 - Invalid path or query parameter
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>>
            handleTypeMismatch(
                MethodArgumentTypeMismatchException ex) {

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Invalid parameter: " + ex.getName()
        );
    }

    // 401 - Authentication required
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>>
            handleAuthentication(
                AuthenticationException ex) {

        return buildResponse(
            HttpStatus.UNAUTHORIZED,
            "Authentication is required"
        );
    }

    // 403 - Access denied
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>>
            handleAccessDenied(
                AccessDeniedException ex) {

        return buildResponse(
            HttpStatus.FORBIDDEN,
            "You do not have permission for this operation"
        );
    }

    // 409 - Database constraint violation
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>>
            handleDataIntegrity(
                DataIntegrityViolationException ex) {

        return buildResponse(
            HttpStatus.CONFLICT,
            "Operation conflicts with database constraints"
        );
    }

    // 409 - Concurrent update conflict
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Map<String, Object>>
            handleConcurrency(
                ConcurrencyFailureException ex) {

        return buildResponse(
            HttpStatus.CONFLICT,
            "Record was modified by another request. Refresh and try again."
        );
    }

    // 500 - Unexpected server error
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>>
            handleGeneralException(Exception ex) {

        logger.error("Unexpected application error", ex);

        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected server error occurred"
        );
    }

    // Common error response format
    private ResponseEntity<Map<String, Object>>
            buildResponse(
                HttpStatus status,
                String message) {

        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("timestamp", LocalDateTime.now());
        response.put("status", status.value());
        response.put("error", status.getReasonPhrase());
        response.put("message", message);

        return ResponseEntity
                .status(status)
                .body(response);
    }
}