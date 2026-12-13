package com.codeday.rooms.common;

import org.springframework.http.HttpStatus;

/** Every rejection the API can return, with its HTTP status. */
public enum ErrorCode {
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
	FORBIDDEN(HttpStatus.FORBIDDEN),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	INVALID(HttpStatus.BAD_REQUEST),
	CAPACITY(HttpStatus.BAD_REQUEST),
	NOT_AVAILABLE(HttpStatus.CONFLICT),
	OVERLAP(HttpStatus.CONFLICT),
	ALREADY_CANCELLED(HttpStatus.CONFLICT),
	DUPLICATE(HttpStatus.CONFLICT);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}
}
