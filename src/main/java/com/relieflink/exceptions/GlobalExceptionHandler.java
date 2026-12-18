package com.relieflink.exceptions;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;

import jakarta.persistence.PessimisticLockException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.relieflink.dto.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return buildErrorResponse(
			HttpStatus.BAD_REQUEST,
			"Validation failed for one or more fields.",
			request.getRequestURI(),
			fieldErrors
		);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
			fieldErrors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage());
		}
		return buildErrorResponse(
			HttpStatus.BAD_REQUEST,
			"Request constraint validation failed.",
			request.getRequestURI(),
			fieldErrors
		);
	}

	@ExceptionHandler({
		BadRequestException.class,
		HttpMessageNotReadableException.class,
		MissingServletRequestParameterException.class,
		MethodArgumentTypeMismatchException.class
	})
	public ResponseEntity<ApiErrorResponse> handleBadRequest(
			Exception ex,
			HttpServletRequest request) {
		String message = ex instanceof BadRequestException
			? ex.getMessage()
			: "Invalid request payload or parameter.";
		return buildErrorResponse(HttpStatus.BAD_REQUEST, message, request.getRequestURI(), null);
	}

	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<ApiErrorResponse> handleUnauthorized(
			AuthenticationException ex,
			HttpServletRequest request) {
		String message = ex instanceof DisabledException
			? "This account has been deactivated. Contact an administrator."
			: "Authentication is required or credentials are invalid.";
		return buildErrorResponse(
			HttpStatus.UNAUTHORIZED,
			message,
			request.getRequestURI(),
			null
		);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ApiErrorResponse> handleForbidden(
			AccessDeniedException ex,
			HttpServletRequest request) {
		return buildErrorResponse(
			HttpStatus.FORBIDDEN,
			"You do not have permission to access this resource.",
			request.getRequestURI(),
			null
		);
	}

	@ExceptionHandler({ ResourceNotFoundException.class, NoResourceFoundException.class })
	public ResponseEntity<ApiErrorResponse> handleNotFound(
			Exception ex,
			HttpServletRequest request) {
		String message = ex instanceof ResourceNotFoundException
			? ex.getMessage()
			: "Requested resource was not found.";
		return buildErrorResponse(HttpStatus.NOT_FOUND, message, request.getRequestURI(), null);
	}

	@ExceptionHandler({
		ConflictException.class,
		DataIntegrityViolationException.class,
		ConcurrencyFailureException.class,
		PessimisticLockException.class
	})
	public ResponseEntity<ApiErrorResponse> handleConflict(
			Exception ex,
			HttpServletRequest request) {
		String message;
		if (ex instanceof ConflictException) {
			message = ex.getMessage();
		} else if (ex instanceof OptimisticLockingFailureException
				|| ex instanceof ConcurrencyFailureException
				|| ex instanceof PessimisticLockException) {
			message = "The resource was modified concurrently. Please refresh and retry.";
		} else {
			message = "Operation conflicts with existing data or database constraints.";
		}
		return buildErrorResponse(HttpStatus.CONFLICT, message, request.getRequestURI(), null);
	}

	@ExceptionHandler(UnprocessableEntityException.class)
	public ResponseEntity<ApiErrorResponse> handleUnprocessableEntity(
			UnprocessableEntityException ex,
			HttpServletRequest request) {
		return buildErrorResponse(
			HttpStatus.UNPROCESSABLE_CONTENT,
			ex.getMessage(),
			request.getRequestURI(),
			null
		);
	}

	@ExceptionHandler({ PayloadTooLargeException.class, MaxUploadSizeExceededException.class })
	public ResponseEntity<ApiErrorResponse> handlePayloadTooLarge(
			Exception ex,
			HttpServletRequest request) {
		String message = ex instanceof PayloadTooLargeException
			? ex.getMessage()
			: "Uploaded evidence exceeds the maximum permitted file size.";
		return buildErrorResponse(HttpStatus.valueOf(413), message, request.getRequestURI(), null);
	}

	@ExceptionHandler(UnsupportedMediaTypeException.class)
	public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(
			UnsupportedMediaTypeException ex,
			HttpServletRequest request) {
		return buildErrorResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getMessage(), request.getRequestURI(), null);
	}

	@ExceptionHandler(TooManyRequestsException.class)
	public ResponseEntity<ApiErrorResponse> handleTooManyRequests(
			TooManyRequestsException ex,
			HttpServletRequest request) {
		return buildErrorResponse(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request.getRequestURI(), null);
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
			HttpRequestMethodNotSupportedException ex,
			HttpServletRequest request) {
		return buildErrorResponse(
			HttpStatus.METHOD_NOT_ALLOWED,
			"HTTP method '" + ex.getMethod() + "' is not supported for this endpoint.",
			request.getRequestURI(),
			null
		);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleGenericException(
			Exception ex,
			HttpServletRequest request) {
		log.error("Unhandled exception on path {}", request.getRequestURI(), ex);
		return buildErrorResponse(
			HttpStatus.INTERNAL_SERVER_ERROR,
			"An unexpected internal error occurred.",
			request.getRequestURI(),
			null
		);
	}

	private ResponseEntity<ApiErrorResponse> buildErrorResponse(
			HttpStatus status,
			String message,
			String path,
			Map<String, String> fieldErrors) {
		ApiErrorResponse body = new ApiErrorResponse(
			LocalDateTime.now(),
			status.value(),
			status.getReasonPhrase(),
			message,
			path,
			fieldErrors
		);
		return ResponseEntity.status(status).body(body);
	}
}
