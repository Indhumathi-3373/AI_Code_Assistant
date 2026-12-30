package com.codementor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatSendRequest(
        Long conversationId,

        @NotBlank(message = "Message cannot be empty.")
        @Size(max = 15000, message = "Message must be 15,000 characters or fewer.")
        String message
) {
}
