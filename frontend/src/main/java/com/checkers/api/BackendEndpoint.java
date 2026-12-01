package com.checkers.api;

public final class BackendEndpoint {
    private static final String BASE_URL = System.getenv().getOrDefault(
            "CHECKERS_BACKEND_URL", "https://neapolitancheckers.onrender.com")
            .replaceAll("/+$", "");

    private BackendEndpoint() {}

    public static String http(String path) {
        return BASE_URL + path;
    }

    public static String websocket(String path) {
        return BASE_URL.replaceFirst("^http", "ws") + path;
    }
}
