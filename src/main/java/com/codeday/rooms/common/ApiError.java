package com.codeday.rooms.common;

/** The body of every error response: {"error": "OVERLAP", "message": "..."}. */
public record ApiError(String error, String message) {
}
