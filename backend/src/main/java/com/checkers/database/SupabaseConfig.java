package com.checkers.database;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;

public final class SupabaseConfig {
    private static final String URL = System.getenv().getOrDefault(
            "SUPABASE_URL", "https://mqsuzuyrkxldbyftjujm.supabase.co");
    private static final String API_KEY = System.getenv("SUPABASE_SECRET_KEY");

    private SupabaseConfig() {}

    static HttpRequest.Builder request(String path) {
        if (URL.isBlank() || API_KEY == null || API_KEY.isBlank()) {
            throw new IllegalStateException("Supabase URL/API key is not configured.");
        }

        HttpRequest.Builder request = HttpRequest.newBuilder(
                        URI.create(URL.replaceAll("/+$", "") + "/rest/v1/" + path))
                .timeout(Duration.ofSeconds(20))
                .header("apikey", API_KEY)
                .header("Accept", "application/json");

        // Legacy service_role JWTs also use the bearer header.
        if (!API_KEY.startsWith("sb_secret_")) {
            request.header("Authorization", "Bearer " + API_KEY);
        }
        return request;
    }
}
