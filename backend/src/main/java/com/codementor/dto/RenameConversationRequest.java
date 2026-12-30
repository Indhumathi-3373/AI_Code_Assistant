package com.codementor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameConversationRequest(
        @NotBlank(message = "Conversation title cannot be empty.")
        @Size(max = 160, message = "Title must be 160 characters or fewer.")
        String title
) {
}
