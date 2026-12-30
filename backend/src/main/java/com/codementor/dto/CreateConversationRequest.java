package com.codementor.dto;

import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @Size(max = 160, message = "Title must be 160 characters or fewer.")
        String title
) {
}
