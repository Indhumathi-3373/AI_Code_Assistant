package com.codementor.dto;

public record ChatExchangeResponse(
        ConversationSummaryResponse conversation,
        MessageResponse userMessage,
        MessageResponse assistantMessage
) {
}
