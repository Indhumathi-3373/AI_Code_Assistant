package com.codementor.ai;

import com.codementor.dto.StructuredTutorResponse;
import com.codementor.exception.AiServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class AiResponseValidator {

    public StructuredTutorResponse validateAndNormalize(StructuredTutorResponse raw) {
        if (raw == null) {
            throw invalidResponse("AI returned an empty structured response.");
        }

        String responseType = normalizeRequired(raw.responseType(), "responseType").toUpperCase();
        if (!TutorSchemaDefinition.ALLOWED_RESPONSE_TYPES.contains(responseType)) {
            throw invalidResponse("AI returned an unsupported response type.");
        }

        String topic = normalizeRequired(raw.topic(), "topic");
        String directAnswer = normalizeRequired(raw.directAnswer(), "directAnswer");

        List<StructuredTutorResponse.ApproachItem> approaches = null;
        if (raw.approaches() != null && !raw.approaches().isEmpty()) {
            approaches = raw.approaches().stream()
                    .filter(Objects::nonNull)
                    .map(a -> new StructuredTutorResponse.ApproachItem(
                            cleanNullable(a.name()),
                            cleanNullable(a.explanation()),
                            cleanCodeNullable(a.javaCode()),
                            cleanNullable(a.timeComplexity()),
                            cleanNullable(a.spaceComplexity())
                    ))
                    .filter(a -> a.name() != null || a.explanation() != null || a.javaCode() != null)
                    .toList();
            if (approaches.isEmpty()) {
                approaches = null;
            }
        }

        return new StructuredTutorResponse(
                responseType,
                topic,
                directAnswer,
                cleanNullable(raw.definition()),
                cleanNullable(raw.purpose()),
                cleanNullable(raw.explanation()),
                approaches,
                cleanList(raw.dryRun()),
                cleanCodeNullable(raw.javaCode()),
                cleanNullable(raw.timeComplexity()),
                cleanNullable(raw.spaceComplexity()),
                cleanList(raw.edgeCases()),
                cleanList(raw.practiceQuestions()),
                cleanList(raw.hints())
        );
    }

    public String toPlainTextSummary(StructuredTutorResponse response) {
        if (response == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(response.topic()).append(": ").append(response.directAnswer());
        if (response.explanation() != null) {
            sb.append("\n\n").append(response.explanation());
        }
        if (response.javaCode() != null) {
            sb.append("\n\n```java\n").append(response.javaCode()).append("\n```");
        }
        return sb.toString();
    }

    private String normalizeRequired(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw invalidResponse("AI response missed required field: " + fieldName);
        }
        return value.trim();
    }

    private String cleanNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String cleanCodeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        // Preserve indentation inside code blocks while removing only outer blank lines.
        return value.replaceAll("^\\r?\\n+", "").replaceAll("\\s+$", "");
    }

    private List<String> cleanList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<String> cleaned = values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private AiServiceException invalidResponse(String message) {
        return new AiServiceException(HttpStatus.BAD_GATEWAY, "AI_INVALID_RESPONSE", message);
    }
}
