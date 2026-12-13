package com.codeday.rooms.acceptance;

/** Error codes agreed on for the API and the acceptance tests. */
public final class ErrorCodes {
    public static final String UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String INVALID = "INVALID";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String DUPLICATE = "DUPLICATE";
    public static final String CAPACITY = "CAPACITY";
    public static final String NOT_AVAILABLE = "NOT_AVAILABLE";
    public static final String OVERLAP = "OVERLAP";
    public static final String ALREADY_CANCELLED = "ALREADY_CANCELLED";
    /** Returned by ProxyBridge while no real implementation is wired. */
    public static final String NOT_IMPLEMENTED = "NOT_IMPLEMENTED";

    private ErrorCodes() {
    }
}
