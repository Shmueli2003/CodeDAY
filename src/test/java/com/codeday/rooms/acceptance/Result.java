package com.codeday.rooms.acceptance;

/**
 * Outcome of a bridge operation: either ok with a value, or a rejection with an error code.
 */
public record Result<T>(boolean ok, String errorCode, T value) {

    public static <T> Result<T> success(T value) {
        return new Result<>(true, null, value);
    }

    public static <T> Result<T> failure(String errorCode) {
        return new Result<>(false, errorCode, null);
    }
}
