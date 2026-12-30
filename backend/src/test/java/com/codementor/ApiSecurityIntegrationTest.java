package com.codementor;

import com.codementor.ai.OpenAiService;
import com.codementor.dto.StructuredTutorResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OpenAiService openAiService;

    private record RegisteredUser(String accessToken, Cookie refreshCookie) {
    }

    private RegisteredUser registerUser(String prefix) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String body = """
                {
                  "username": "%s_%s",
                  "email": "%s_%s@example.com",
                  "password": "StrongPassword123!"
                }
                """.formatted(prefix, suffix, prefix, suffix);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("HttpOnly")))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        Cookie cookie = result.getResponse().getCookie("cm_refresh_token");
        assertThat(cookie).isNotNull();
        return new RegisteredUser(json.get("accessToken").asText(), cookie);
    }

    @Test
    void rejectsUnauthenticatedAccessToProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/conversations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is recursion?\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesUserIsolationAcrossConversations() throws Exception {
        RegisteredUser userA = registerUser("alice");
        RegisteredUser userB = registerUser("bob");

        MvcResult createResult = mockMvc.perform(post("/api/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Alice Private Chat\"}"))
                .andExpect(status().isCreated())
                .andReturn();

        long conversationId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // User B must not read, rename, delete, or fetch messages for User A's conversation.
        mockMvc.perform(get("/api/conversations/" + conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/conversations/" + conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hijacked\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/conversations/" + conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/conversations/" + conversationId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rotatesRefreshTokenAndRejectsReplay() throws Exception {
        RegisteredUser user = registerUser("rotate");

        MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(user.refreshCookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        Cookie newCookie = refreshed.getResponse().getCookie("cm_refresh_token");
        assertThat(newCookie).isNotNull();
        assertThat(newCookie.getValue()).isNotEqualTo(user.refreshCookie().getValue());

        // Reusing the old cookie must fail AND revoke the active session.
        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(user.refreshCookie()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(newCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookie() throws Exception {
        RegisteredUser user = registerUser("logout");

        mockMvc.perform(post("/api/auth/logout")
                        .cookie(user.refreshCookie()))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(user.refreshCookie()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsCrossOriginRefreshRequest() throws Exception {
        RegisteredUser user = registerUser("csrf");

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "https://evil.example.com")
                        .cookie(user.refreshCookie()))
                .andExpect(status().isForbidden());
    }

    @Test
    void chatPersistsUserAndAssistantMessagesAndAutoTitlesConversation() throws Exception {
        RegisteredUser user = registerUser("chat");

        StructuredTutorResponse mocked = new StructuredTutorResponse(
                "CONCEPTUAL",
                "Sliding Window",
                "Sliding Window reuses work across contiguous subarrays or substrings.",
                "A two-pointer technique for contiguous ranges.",
                "Turns nested loops into O(n) scans.",
                "Expand right pointer and shrink left pointer when invariant breaks.",
                null,
                null,
                "int left = 0;\nfor (int right = 0; right < nums.length; right++) {}",
                "O(n)",
                "O(1)",
                List.of("Empty array"),
                List.of("Maximum Average Subarray I", "Longest Substring Without Repeating Characters", "Minimum Size Subarray Sum"),
                null
        );
        when(openAiService.generateTutorResponse(anyList())).thenReturn(mocked);

        MvcResult chatResult = mockMvc.perform(post("/api/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Explain sliding window in Java\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.title").value("Sliding Window"))
                .andExpect(jsonPath("$.userMessage.role").value("USER"))
                .andExpect(jsonPath("$.assistantMessage.role").value("ASSISTANT"))
                .andExpect(jsonPath("$.assistantMessage.structuredContent.responseType").value("CONCEPTUAL"))
                .andReturn();

        long conversationId = objectMapper.readTree(chatResult.getResponse().getContentAsString())
                .get("conversation").get("id").asLong();

        mockMvc.perform(get("/api/conversations/" + conversationId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void rejectsDuplicateRegistrationWithConflict() throws Exception {
        String body = """
                {
                  "username": "dupuser_fixed",
                  "email": "dupuser_fixed@example.com",
                  "password": "StrongPassword123!"
                }
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }
}
