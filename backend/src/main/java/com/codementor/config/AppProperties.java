package com.codementor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String frontendUrl,
        Jwt jwt,
        Cookie cookie,
        RateLimit rateLimit,
        Ai ai
) {
    public record Jwt(
            String secret,
            long accessTokenExpirationMs,
            long refreshTokenExpirationMs
    ) {
    }

    public record Cookie(
            String name,
            String path,
            boolean secure,
            String sameSite
    ) {
    }

    public record RateLimit(
            int authMaxRequests,
            int authWindowSeconds,
            int chatMaxRequests,
            int chatWindowSeconds
    ) {
    }

    public record Ai(
            String apiKey,
            String baseUrl,
            String model,
            int connectTimeoutMs,
            int readTimeoutMs,
            int maxOutputTokens,
            int contextMaxMessages,
            int contextMaxChars
    ) {
    }
}
