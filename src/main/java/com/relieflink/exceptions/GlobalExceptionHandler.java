package com.relieflink.exceptions;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.bind
    .MethodArgumentNotValidException;

import org.springframework.web.server
    .ResponseStatusException;

import org.springframework.security.core
    .AuthenticationException;

import org.springframework.security.access
    .AccessDeniedException;

import org.springframework.dao
    .DataIntegrityViolationException;

import org.springframework.http.converter
    .HttpMessageNotReadableException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(
        MethodArgumentNotValidException.class
    )
    public ResponseEntity<?> handleValidation(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors =
            new HashMap<>();

        ex.getBindingResult()
          .getFieldErrors()
          .forEach(error ->
              errors.put(
                  error.getField(),
                  error.getDefaultMessage()
              )
          );

        return ResponseEntity.badRequest().body(
            Map.of(
                "message", "Validation failed",
                "errors", errors
            )
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> handleStatusException(
            ResponseStatusException ex) {

        return ResponseEntity
            .status(ex.getStatusCode())
            .body(
                Map.of(
                    "message",
                    ex.getReason() == null
                        ? "Request failed"
                        : ex.getReason()
                )
            );
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<?> handleAuthentication(
            AuthenticationException ex) {

        return ResponseEntity.status(401).body(
            Map.of("message", "Invalid credentials")
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<?> handleAccessDenied(
            AccessDeniedException ex) {

        return ResponseEntity.status(403).body(
            Map.of("message", "Access denied")
        );
    }

    @ExceptionHandler(
        DataIntegrityViolationException.class
    )
    public ResponseEntity<?> handleConflict(
            DataIntegrityViolationException ex) {

        return ResponseEntity.status(409).body(
            Map.of("message", "Database constraint conflict")
        );
    }

    @ExceptionHandler(
        HttpMessageNotReadableException.class
    )
    public ResponseEntity<?> handleInvalidJson(
            HttpMessageNotReadableException ex) {

        return ResponseEntity.badRequest().body(
            Map.of("message", "Invalid request body")
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleException(
            Exception ex) {

        log.error("Unexpected application error", ex);

        return ResponseEntity.status(500).body(
            Map.of("message", "Internal server error")
        );
    }
}