package com.homeguard.common.error;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler
	ResponseEntity<ApiError> handle(ApiException ex) {
		return respond(ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(MethodArgumentNotValidException ex) {
		List<ApiError.FieldError> fields = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(e -> new ApiError.FieldError(e.getField(), e.getDefaultMessage()))
			.toList();
		return validation(fields);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(HandlerMethodValidationException ex) {
		List<ApiError.FieldError> fields = ex.getParameterValidationResults()
			.stream()
			.flatMap(r -> r.getResolvableErrors()
				.stream()
				.map(e -> new ApiError.FieldError(r.getMethodParameter().getParameterName(), e.getDefaultMessage())))
			.toList();
		return validation(fields);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(MissingServletRequestParameterException ex) {
		return validation(List.of(new ApiError.FieldError(ex.getParameterName(), "is required")));
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(MethodArgumentTypeMismatchException ex) {
		return validation(List.of(new ApiError.FieldError(ex.getName(), "has an invalid value")));
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(HttpMessageNotReadableException ex) {
		return respond(ErrorCode.MALFORMED_REQUEST, "The request body could not be read");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(NoResourceFoundException ex) {
		return respond(ErrorCode.NOT_FOUND, "The requested resource was not found");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(HttpRequestMethodNotSupportedException ex) {
		return respond(ErrorCode.METHOD_NOT_ALLOWED, "This method is not supported here");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(HttpMediaTypeNotSupportedException ex) {
		return respond(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Send the request body as application/json");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(AuthenticationException ex) {
		return respond(ErrorCode.UNAUTHENTICATED, "Authentication is required");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(AccessDeniedException ex) {
		return respond(ErrorCode.FORBIDDEN, "You are not allowed to do this");
	}

	@ExceptionHandler({ DataIntegrityViolationException.class, OptimisticLockingFailureException.class })
	ResponseEntity<ApiError> handleConflict(Exception ex) {
		log.warn("Write conflict: {}", ex.getClass().getSimpleName());
		return respond(ErrorCode.CONFLICT, "This conflicts with existing data. Refresh and try again");
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handle(Exception ex) {
		log.error("Unhandled error", ex);
		return respond(ErrorCode.INTERNAL_ERROR, "Something went wrong. Please try again");
	}

	private ResponseEntity<ApiError> validation(List<ApiError.FieldError> fields) {
		return ResponseEntity.badRequest()
			.body(ApiError.of(ErrorCode.VALIDATION_FAILED, "Please check the highlighted fields", fields));
	}

	private ResponseEntity<ApiError> respond(ErrorCode code, String message) {
		return ResponseEntity.status(code.status()).body(ApiError.of(code, message));
	}

}
