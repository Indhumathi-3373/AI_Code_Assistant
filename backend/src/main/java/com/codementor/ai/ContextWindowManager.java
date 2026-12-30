package com.codementor.ai;

import com.codementor.config.AppProperties;
import com.codementor.dto.StructuredTutorResponse;
import com.codementor.entity.Message;
import com.codementor.entity.MessageRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
public class ContextWindowManager {
    private final int maxMessages;
    private final int maxChars;
    private final ObjectMapper objectMapper;
    private final AiResponseValidator responseValidator;

    public ContextWindowManager(
            AppProperties properties,
            ObjectMapper objectMapper,
            AiResponseValidator responseValidator
    ) {
        this.maxMessages = Math.max(2, properties.ai().contextMaxMessages());
        this.maxChars = Math.max(2000, properties.ai().contextMaxChars());
        this.objectMapper = objectMapper;
        this.responseValidator = responseValidator;
    }

    /**
     * Converts recent messages (supplied newest-first from DB) into a bounded,
     * chronological list of Responses API input items within the configured limits.
     */
    public List<Map<String, String>> buildInputMessages(List<Message> recentMessagesNewestFirst) {
        List<Map<String, String>> selected = new ArrayList<>();
        int usedChars = 0;

        for (Message msg : recentMessagesNewestFirst) {
            if (selected.size() >= maxMessages) {
                break;
            }
            String role = msg.getRole() == MessageRole.USER ? "user" : "assistant";
            String text = extractContextText(msg);
            if (text.isBlank()) {
                continue;
            }
            if (!selected.isEmpty() && usedChars + text.length() > maxChars) {
                break;
            }
            if (text.length() > maxChars) {
                text = text.substring(0, maxChars);
            }
            selected.add(Map.of("role", role, "content", text));
            usedChars += text.length();
        }

        Collections.reverse(selected);
        return selected;
    }

    private String extractContextText(Message msg) {
        if (msg.getRole() == MessageRole.USER) {
            return msg.getContent() == null ? "" : msg.getContent().trim();
        }
        try {
            StructuredTutorResponse structured = objectMapper.readValue(msg.getContent(), StructuredTutorResponse.class);
            return responseValidator.toPlainTextSummary(structured);
        } catch (Exception ignored) {
            return msg.getContent() == null ? "" : msg.getContent().trim();
        }
    }
}
