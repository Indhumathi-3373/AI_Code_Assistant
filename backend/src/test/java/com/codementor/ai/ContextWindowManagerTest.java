package com.codementor.ai;

import com.codementor.config.AppProperties;
import com.codementor.entity.Conversation;
import com.codementor.entity.Message;
import com.codementor.entity.MessageRole;
import com.codementor.entity.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ContextWindowManagerTest {

    @Test
    void respectsMaxMessagesAndReturnsChronologicalOrder() {
        AppProperties props = new AppProperties(
                "http://localhost:5173",
                new AppProperties.Jwt("dGVzdA==", 900000L, 604800000L),
                new AppProperties.Cookie("cm", "/api/auth", false, "Lax"),
                new AppProperties.RateLimit(10, 60, 30, 60),
                new AppProperties.Ai("", "https://api.openai.com/v1", "gpt-4o-mini", 5000, 5000, 2000, 2, 10000)
        );
        ContextWindowManager manager = new ContextWindowManager(props, new ObjectMapper(), new AiResponseValidator());
        User u = new User("u", "u@e.com", "h");
        Conversation c = new Conversation(u, "Test");

        // Supply newest-first just like MessageRepository query.
        List<Message> newestFirst = List.of(
                new Message(c, MessageRole.USER, "third"),
                new Message(c, MessageRole.ASSISTANT, "second"),
                new Message(c, MessageRole.USER, "first")
        );

        List<Map<String, String>> result = manager.buildInputMessages(newestFirst);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsEntry("role", "assistant").containsEntry("content", "second");
        assertThat(result.get(1)).containsEntry("role", "user").containsEntry("content", "third");
    }
}
