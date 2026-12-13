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

	@ExceptionHandler({
			HttpMessageNotReadableException.class,
			MethodArgumentNotValidException.class,
			HandlerMethodValidationException.class,
			MissingServletRequestParameterException.class,
			MissingRequestHeaderException.class,
			MethodArgumentTypeMismatchException.class })
	ResponseEntity<ApiError> invalidInput(Exception e) {
		return respond(ErrorCode.INVALID, "Invalid request: " + e.getMessage());
	}

	private static ResponseEntity<ApiError> respond(ErrorCode code, String message) {
		return ResponseEntity.status(code.status()).body(new ApiError(code.name(), message));
	}
}
