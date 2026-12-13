package com.codeday.rooms.acceptance;

/** Chooses the bridge the acceptance tests run against. */
public final class Driver {

    private Driver() {
    }

    /** baseUrl of the running application, e.g. http://localhost:8080 */
    public static Bridge getBridge(String baseUrl) {
        ProxyBridge proxy = new ProxyBridge();
        proxy.setReal(new RealBridge(baseUrl));
        return proxy;
    }
}
