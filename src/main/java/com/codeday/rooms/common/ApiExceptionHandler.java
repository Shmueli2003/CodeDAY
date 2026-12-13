package com.codeday.rooms.common;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns rejections into one JSON error format with the right HTTP status. */
@RestControllerAdvice
public class ApiExceptionHandler {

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

	private static ResponseEntity<ApiError> invalid(String message) {
		return respond(ErrorCode.INVALID, message);
	}

	private static ResponseEntity<ApiError> respond(ErrorCode code, String message) {
		return ResponseEntity.status(code.status()).body(new ApiError(code.name(), message));
	}
}
