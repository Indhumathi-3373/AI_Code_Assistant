package com.codementor.dto;

public record AuthResponse(
        String accessToken,
        long expiresInMs,
        UserResponse user
) {
}
