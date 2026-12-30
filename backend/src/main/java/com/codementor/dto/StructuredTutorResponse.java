package com.codementor.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record StructuredTutorResponse(
        String responseType,
        String topic,
        String directAnswer,
        String definition,
        String purpose,
        String explanation,
        List<ApproachItem> approaches,
        List<String> dryRun,
        String javaCode,
        String timeComplexity,
        String spaceComplexity,
        List<String> edgeCases,
        List<String> practiceQuestions,
        List<String> hints
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApproachItem(
            String name,
            String explanation,
            String javaCode,
            String timeComplexity,
            String spaceComplexity
    ) {
    }
}
