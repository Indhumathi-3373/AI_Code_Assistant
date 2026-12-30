package com.codementor.dto;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        Map<String, String> fieldErrors
) {
    public static ApiErrorResponse of(int status, String code, String message) {
        return new ApiErrorResponse(Instant.now(), status, code, message, null);
    }

    public static ApiErrorResponse validation(String message, Map<String, String> fieldErrors) {
        return new ApiErrorResponse(Instant.now(), 400, "VALIDATION_ERROR", message, fieldErrors);
    }
}
