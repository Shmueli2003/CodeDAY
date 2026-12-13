package com.codeday.rooms.acceptance;

/** Chooses the bridge the acceptance tests run against. */
public final class Driver {

    private Driver() {
    }

    public static Bridge getBridge() {
        ProxyBridge proxy = new ProxyBridge();
        // proxy.setReal(new RealBridge(...));  // wired once the API exists
        return proxy;
    }
}
