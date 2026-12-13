package com.codeday.rooms.common;

/**
 * A request the system rejects on purpose. Throw it before anything is saved,
 * so a rejected request leaves the data unchanged.
 */
public class AppException extends RuntimeException {

	private final ErrorCode code;

	public AppException(ErrorCode code, String message) {
		super(message);
		this.code = code;
	}

	public ErrorCode code() {
		return code;
	}
}
