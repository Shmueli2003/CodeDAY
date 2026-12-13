package com.codeday.rooms.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns rejections into one JSON error format with the right HTTP status. */
@RestControllerAdvice
public class ApiExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(AppException.class)
	ResponseEntity<ApiError> rejected(AppException e) {
		return respond(e.code(), e.getMessage());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ApiError> unreadableBody(HttpMessageNotReadableException e) {
		return invalid("Request body is missing or is not valid JSON");
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	ResponseEntity<ApiError> missingParameter(MissingServletRequestParameterException e) {
		return invalid("Missing parameter: " + e.getParameterName());
	}

	@ExceptionHandler(MissingRequestHeaderException.class)
	ResponseEntity<ApiError> missingHeader(MissingRequestHeaderException e) {
		return invalid("Missing header: " + e.getHeaderName());
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ApiError> malformedValue(MethodArgumentTypeMismatchException e) {
		return invalid("Invalid value for " + e.getName());
	}

	@ExceptionHandler({ MethodArgumentNotValidException.class, HandlerMethodValidationException.class })
	ResponseEntity<ApiError> failedValidation(Exception e) {
		return invalid("Invalid request");
	}

	/**
	 * A bug, not a rejection: log it and answer 500 in the shared format,
	 * without internal details. Spring's own HTTP errors keep their status.
	 */
	@ExceptionHandler(RuntimeException.class)
	ResponseEntity<ApiError> unexpected(RuntimeException e) {
		if (e instanceof ErrorResponse spring) {
			return ResponseEntity.status(spring.getStatusCode()).build();
		}
		log.error("Unexpected error", e);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiError("INTERNAL", "Unexpected server error"));
	}

	private static ResponseEntity<ApiError> invalid(String message) {
		return respond(ErrorCode.INVALID, message);
	}

	private static ResponseEntity<ApiError> respond(ErrorCode code, String message) {
		return ResponseEntity.status(code.status()).body(new ApiError(code.name(), message));
	}
}
