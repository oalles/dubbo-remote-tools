package io.github.oalles.remotetools.core.util;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.oalles.remotetools.core.ToolDescriptor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorEnvelopeUtilsTests {

    @Test
    void toErrorEnvelopeJsonIncludesUpstreamInfo() {
        ToolDescriptor descriptor = new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                JacksonUtils.createObjectNode(),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("com.example.AddRequest"),
                        null,
                        null,
                        3000
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                null,
                null
        );

        String json = ErrorEnvelopeUtils.toErrorEnvelopeJson(new IllegalStateException("Boom"), descriptor);
        JsonNode root = JacksonUtils.readTree(json);

        assertThat(root.path("code").asText()).isEqualTo("UPSTREAM_ERROR");
        assertThat(root.path("message").asText()).isEqualTo("Boom");
        assertThat(root.path("details").path("exception").asText())
                .isEqualTo("java.lang.IllegalStateException");
        assertThat(root.path("upstream").path("service").asText())
                .isEqualTo("com.example.MathService");
        assertThat(root.path("upstream").path("method").asText()).isEqualTo("add");
    }

    @Test
    void validationErrorEnvelopeUsesValidationCode() {
        ToolDescriptor descriptor = new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                JacksonUtils.createObjectNode(),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("com.example.AddRequest"),
                        null,
                        null,
                        3000
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                null,
                null
        );

        String json = ErrorEnvelopeUtils.validationErrorEnvelope("Invalid tool input", descriptor);
        JsonNode root = JacksonUtils.readTree(json);

        assertThat(root.path("code").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(root.path("message").asText()).isEqualTo("Invalid tool input");
    }
}
