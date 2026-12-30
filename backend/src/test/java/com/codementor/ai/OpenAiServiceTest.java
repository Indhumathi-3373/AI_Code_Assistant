package com.codementor.ai;

import com.codementor.config.AppProperties;
import com.codementor.dto.StructuredTutorResponse;
import com.codementor.exception.AiServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class OpenAiServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SystemPromptProvider promptProvider = new SystemPromptProvider();
    private final TutorSchemaDefinition schemaDefinition = new TutorSchemaDefinition();
    private final AiResponseValidator validator = new AiResponseValidator();

    private AppProperties props(String apiKey) {
        return new AppProperties(
                "http://localhost:5173",
                new AppProperties.Jwt("dGVzdC1zZWNyZXQtMzItYnl0ZXMtbG9uZy1mb3ItdGVzdHM=", 900000L, 604800000L),
                new AppProperties.Cookie("cm_refresh_token", "/api/auth", false, "Lax"),
                new AppProperties.RateLimit(10, 60, 30, 60),
                new AppProperties.Ai(apiKey, "https://api.openai.com/v1", "gpt-4o-mini", 5000, 5000, 2000, 12, 12000)
        );
    }

    @Test
    void parsesValidResponsesApiStructuredOutput() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.openai.com/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiService service = new OpenAiService(builder.build(), objectMapper, promptProvider, schemaDefinition, validator, props("sk-test-key"));

        String structuredJson = """
                {
                  "responseType": "CONCEPTUAL",
                  "topic": "Binary Search",
                  "directAnswer": "Binary Search finds a target in a sorted array in O(log n) time.",
                  "definition": "A divide-and-conquer search algorithm.",
                  "purpose": "Much faster than linear scan on sorted data.",
                  "explanation": "Repeatedly halve the search interval.",
                  "approaches": null,
                  "dryRun": null,
                  "javaCode": "int mid = left + (right - left) / 2;",
                  "timeComplexity": "O(log n)",
                  "spaceComplexity": "O(1)",
                  "edgeCases": ["Empty array"],
                  "practiceQuestions": ["Search Insert Position", "First Bad Version", "Find Minimum in Rotated Sorted Array"],
                  "hints": null
                }
                """;
        String apiEnvelope = """
                {
                  "status": "completed",
                  "output": [
                    {
                      "type": "message",
                      "content": [
                        {
                          "type": "output_text",
                          "text": %s
                        }
                      ]
                    }
                  ]
                }
                """.formatted(toJsonString(structuredJson));

        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer sk-test-key"))
                .andExpect(jsonPath("$.model").value("gpt-4o-mini"))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.text.format.type").value("json_schema"))
                .andExpect(jsonPath("$.text.format.strict").value(true))
                .andRespond(withSuccess(apiEnvelope, MediaType.APPLICATION_JSON));

        StructuredTutorResponse response = service.generateTutorResponse(
                List.of(Map.of("role", "user", "content", "What is Binary Search?"))
        );

        server.verify();
        assertThat(response.responseType()).isEqualTo("CONCEPTUAL");
        assertThat(response.topic()).isEqualTo("Binary Search");
        assertThat(response.timeComplexity()).isEqualTo("O(log n)");
        assertThat(response.practiceQuestions()).hasSize(3);
    }

    @Test
    void throwsServiceUnavailableWhenApiKeyIsMissing() {
        OpenAiService service = new OpenAiService(
                RestClient.builder().baseUrl("https://api.openai.com/v1").build(),
                objectMapper, promptProvider, schemaDefinition, validator, props("   ")
        );

        assertThatThrownBy(() -> service.generateTutorResponse(List.of(Map.of("role", "user", "content", "Hi"))))
                .isInstanceOf(AiServiceException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void handlesRateLimitGracefully() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.openai.com/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiService service = new OpenAiService(builder.build(), objectMapper, promptProvider, schemaDefinition, validator, props("sk-test-key"));

        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> service.generateTutorResponse(List.of(Map.of("role", "user", "content", "Two Sum"))))
                .isInstanceOf(AiServiceException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void handlesMalformedJsonPayloadGracefully() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.openai.com/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiService service = new OpenAiService(builder.build(), objectMapper, promptProvider, schemaDefinition, validator, props("sk-test-key"));

        String apiEnvelope = """
                {
                  "status": "completed",
                  "output": [
                    {
                      "type": "message",
                      "content": [
                        { "type": "output_text", "text": "{not valid json" }
                      ]
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andRespond(withSuccess(apiEnvelope, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.generateTutorResponse(List.of(Map.of("role", "user", "content", "Recursion"))))
                .isInstanceOf(AiServiceException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void handlesRefusalGracefully() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.openai.com/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiService service = new OpenAiService(builder.build(), objectMapper, promptProvider, schemaDefinition, validator, props("sk-test-key"));

        String apiEnvelope = """
                {
                  "status": "completed",
                  "output": [
                    {
                      "type": "message",
                      "content": [
                        { "type": "refusal", "refusal": "Unable to help" }
                      ]
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.openai.com/v1/responses"))
                .andRespond(withSuccess(apiEnvelope, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.generateTutorResponse(List.of(Map.of("role", "user", "content", "test"))))
                .isInstanceOf(AiServiceException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    private String toJsonString(String raw) {
        try {
            return objectMapper.writeValueAsString(raw);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
