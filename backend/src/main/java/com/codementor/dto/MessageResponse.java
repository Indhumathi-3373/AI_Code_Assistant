package com.codementor.dto;

import java.time.Instant;

public record MessageResponse(
        Long id,
        Long conversationId,
        String role,
        String content,
        StructuredTutorResponse structuredContent,
        Instant createdAt
) {
}
