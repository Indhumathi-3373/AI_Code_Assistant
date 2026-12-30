package com.codementor.ai;

import com.codementor.config.AppProperties;
import com.codementor.dto.StructuredTutorResponse;
import com.codementor.exception.AiServiceException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OpenAiService {
    private static final Logger log = LoggerFactory.getLogger(OpenAiService.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final SystemPromptProvider promptProvider;
    private final TutorSchemaDefinition schemaDefinition;
    private final AiResponseValidator responseValidator;
    private final AppProperties.Ai aiProps;

    public OpenAiService(
            RestClient openAiRestClient,
            ObjectMapper objectMapper,
            SystemPromptProvider promptProvider,
            TutorSchemaDefinition schemaDefinition,
            AiResponseValidator responseValidator,
            AppProperties properties
    ) {
        this.restClient = openAiRestClient;
        this.objectMapper = objectMapper;
        this.promptProvider = promptProvider;
        this.schemaDefinition = schemaDefinition;
        this.responseValidator = responseValidator;
        this.aiProps = properties.ai();
    }

    public StructuredTutorResponse generateTutorResponse(List<Map<String, String>> inputMessages) {
        if (aiProps.apiKey() == null || aiProps.apiKey().isBlank()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI_NOT_CONFIGURED",
                    "The AI tutor service is not configured yet. Please set OPENAI_API_KEY on the server."
            );
        }

        Map<String, Object> body = buildRequestBody(inputMessages);
        String rawResponse = executeRequest(body);
        StructuredTutorResponse parsed = parseResponsesApiPayload(rawResponse);
        return responseValidator.validateAndNormalize(parsed);
    }

    private Map<String, Object> buildRequestBody(List<Map<String, String>> inputMessages) {
        Map<String, Object> textFormat = new LinkedHashMap<>();
        textFormat.put("type", "json_schema");
        textFormat.put("name", TutorSchemaDefinition.SCHEMA_NAME);
        textFormat.put("strict", true);
        textFormat.put("schema", schemaDefinition.buildStrictJsonSchema());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", aiProps.model());
        body.put("instructions", promptProvider.getSystemInstructions());
        body.put("input", inputMessages);
        body.put("max_output_tokens", aiProps.maxOutputTokens());
        body.put("store", false);
        body.put("text", Map.of("format", textFormat));
        return body;
    }

    private String executeRequest(Map<String, Object> body) {
        try {
            String response = restClient.post()
                    .uri("/responses")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + aiProps.apiKey().trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            if (response == null || response.isBlank()) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "AI_EMPTY_RESPONSE",
                        "The AI service returned an empty response. Please try again."
                );
            }
            return response;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn("OpenAI API returned HTTP status {} for model {}", status, aiProps.model());
            if (status == 429) {
                throw new AiServiceException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "AI_RATE_LIMITED",
                        "The AI service is currently rate-limited or out of quota. Please wait a moment and try again."
                );
            }
            if (status == 401 || status == 403) {
                throw new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "AI_AUTH_FAILED",
                        "The server's OpenAI API configuration was rejected. Please verify OPENAI_API_KEY and model access."
                );
            }
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_UPSTREAM_ERROR",
                    "The AI service could not process your request right now. Please try again."
            );
        } catch (ResourceAccessException ex) {
            log.warn("OpenAI API request timed out or could not be reached for model {}", aiProps.model());
            throw new AiServiceException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "AI_TIMEOUT",
                    "The AI service took too long to respond. Please try again."
            );
        }
    }

    private StructuredTutorResponse parseResponsesApiPayload(String rawResponse) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);

            String status = root.path("status").asText("");
            if ("incomplete".equalsIgnoreCase(status)) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "AI_INCOMPLETE_RESPONSE",
                        "The AI response was cut off before finishing. Try asking a more focused question."
                );
            }

            String outputText = extractOutputText(root);
            if (outputText == null || outputText.isBlank()) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "AI_EMPTY_OUTPUT",
                        "The AI service did not return usable tutor content. Please try rephrasing your question."
                );
            }

            return objectMapper.readValue(outputText, StructuredTutorResponse.class);
        } catch (AiServiceException ex) {
            throw ex;
        } catch (JsonProcessingException ex) {
            log.warn("Failed to parse OpenAI structured output JSON: {}", ex.getOriginalMessage());
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_INVALID_RESPONSE",
                    "The AI service returned a malformed response. Please try again.",
                    ex
            );
        }
    }

    private String extractOutputText(JsonNode root) {
        JsonNode outputArray = root.path("output");
        if (outputArray.isArray()) {
            for (JsonNode item : outputArray) {
                if (!"message".equals(item.path("type").asText())) {
                    continue;
                }
                JsonNode contentArray = item.path("content");
                if (!contentArray.isArray()) {
                    continue;
                }
                for (JsonNode part : contentArray) {
                    String partType = part.path("type").asText();
                    if ("refusal".equals(partType)) {
                        throw new AiServiceException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "AI_REFUSAL",
                                "I cannot fulfill that request. Please ask a Data Structures, Algorithms, or Java question."
                        );
                    }
                    if ("output_text".equals(partType) && part.path("text").isTextual()) {
                        return part.path("text").asText();
                    }
                }
            }
        }
        if (root.path("output_text").isTextual()) {
            return root.path("output_text").asText();
        }
        return null;
    }
}
