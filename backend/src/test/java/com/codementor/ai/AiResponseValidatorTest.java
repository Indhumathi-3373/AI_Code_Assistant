package com.codementor.ai;

import com.codementor.dto.StructuredTutorResponse;
import com.codementor.exception.AiServiceException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiResponseValidatorTest {

    private final AiResponseValidator validator = new AiResponseValidator();

    @Test
    void normalizesOptionalBlankFieldsAndPreservesJavaIndentation() {
        StructuredTutorResponse raw = new StructuredTutorResponse(
                "conceptual",
                " HashMap ",
                " A HashMap stores key-value pairs with average O(1) lookup. ",
                "   ",
                "Fast lookups by key",
                "Uses buckets and hashing.",
                List.of(),
                List.of("  ", ""),
                "\npublic class Demo {\n    int x = 1;\n}\n  ",
                "O(1) average",
                "O(n)",
                List.of("  Null keys  "),
                List.of("Two Sum", "Valid Anagram", "Group Anagrams"),
                null
        );

        StructuredTutorResponse result = validator.validateAndNormalize(raw);

        assertThat(result.responseType()).isEqualTo("CONCEPTUAL");
        assertThat(result.topic()).isEqualTo("HashMap");
        assertThat(result.definition()).isNull();
        assertThat(result.approaches()).isNull();
        assertThat(result.dryRun()).isNull();
        assertThat(result.javaCode()).isEqualTo("public class Demo {\n    int x = 1;\n}");
        assertThat(result.edgeCases()).containsExactly("Null keys");
        assertThat(result.practiceQuestions()).hasSize(3);
    }

    @Test
    void rejectsUnsupportedResponseType() {
        StructuredTutorResponse raw = new StructuredTutorResponse(
                "INVALID_TYPE", "Topic", "Answer",
                null, null, null, null, null, null, null, null, null, null, null
        );

        assertThatThrownBy(() -> validator.validateAndNormalize(raw))
                .isInstanceOf(AiServiceException.class)
                .hasMessageContaining("unsupported response type");
    }

    @Test
    void rejectsMissingRequiredDirectAnswer() {
        StructuredTutorResponse raw = new StructuredTutorResponse(
                "DEBUGGING", "NullPointerException", "   ",
                null, null, null, null, null, null, null, null, null, null, null
        );

        assertThatThrownBy(() -> validator.validateAndNormalize(raw))
                .isInstanceOf(AiServiceException.class)
                .hasMessageContaining("directAnswer");
    }
}
