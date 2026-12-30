package com.codementor.ai;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class TutorSchemaDefinition {

    public static final String SCHEMA_NAME = "codementor_dsa_response";

    public static final List<String> ALLOWED_RESPONSE_TYPES = List.of(
            "CONCEPTUAL",
            "DSA_PROBLEM",
            "DEBUGGING",
            "HINT_GUIDANCE",
            "COMPLEXITY_ANALYSIS",
            "JAVA_QUESTION",
            "FOLLOW_UP",
            "GENERAL_DSA",
            "CLARIFICATION"
    );

    public Map<String, Object> buildStrictJsonSchema() {
        Map<String, Object> approachProperties = new LinkedHashMap<>();
        approachProperties.put("name", stringSchema("Approach name, e.g. Brute-Force Approach or Optimized Approach"));
        approachProperties.put("explanation", stringSchema("Explanation and why it works or improves on prior approach"));
        approachProperties.put("javaCode", nullableStringSchema("Clean multiline Java implementation"));
        approachProperties.put("timeComplexity", nullableStringSchema("Time complexity in Big-O notation"));
        approachProperties.put("spaceComplexity", nullableStringSchema("Space complexity in Big-O notation"));

        Map<String, Object> approachItem = new LinkedHashMap<>();
        approachItem.put("type", "object");
        approachItem.put("additionalProperties", false);
        approachItem.put("properties", approachProperties);
        approachItem.put("required", List.of("name", "explanation", "javaCode", "timeComplexity", "spaceComplexity"));

        Map<String, Object> properties = new LinkedHashMap<>();
        Map<String, Object> responseTypeSchema = new LinkedHashMap<>();
        responseTypeSchema.put("type", "string");
        responseTypeSchema.put("enum", ALLOWED_RESPONSE_TYPES);

        properties.put("responseType", responseTypeSchema);
        properties.put("topic", stringSchema("Concise topic or problem title"));
        properties.put("directAnswer", stringSchema("Direct, focused answer addressing the exact question asked"));
        properties.put("definition", nullableStringSchema("Beginner-friendly definition for conceptual questions"));
        properties.put("purpose", nullableStringSchema("Why the concept or data structure is needed"));
        properties.put("explanation", nullableStringSchema("Detailed explanation in Markdown (internal working, analogy, bug reasoning, etc.)"));
        properties.put("approaches", nullableArraySchema(approachItem, "Ordered solution approaches (e.g., brute force then optimized)"));
        properties.put("dryRun", nullableStringArraySchema("Step-by-step dry run trace"));
        properties.put("javaCode", nullableStringSchema("Clean multiline Java code or minimal corrected snippet"));
        properties.put("timeComplexity", nullableStringSchema("Time complexity with short justification"));
        properties.put("spaceComplexity", nullableStringSchema("Space complexity with short justification"));
        properties.put("edgeCases", nullableStringArraySchema("Important edge cases to consider"));
        properties.put("practiceQuestions", nullableStringArraySchema("Three practice problems without solutions for conceptual questions"));
        properties.put("hints", nullableStringArraySchema("Progressive hints without spoiling the full answer"));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        return schema;
    }

    private Map<String, Object> stringSchema(String description) {
        return Map.of("type", "string", "description", description);
    }

    private Map<String, Object> nullableStringSchema(String description) {
        return Map.of("type", List.of("string", "null"), "description", description);
    }

    private Map<String, Object> nullableStringArraySchema(String description) {
        return Map.of(
                "type", List.of("array", "null"),
                "items", Map.of("type", "string"),
                "description", description
        );
    }

    private Map<String, Object> nullableArraySchema(Map<String, Object> itemSchema, String description) {
        return Map.of(
                "type", List.of("array", "null"),
                "items", itemSchema,
                "description", description
        );
    }
}
