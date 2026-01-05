package io.github.oalles.remotetools.stub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RemoteDubboToolCallbackValidationTests {

    @Test
    void invalidJsonReturnsValidationError() {
        ToolDescriptor descriptor = descriptor();
        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(new ToolArgsMapper())
                .invoker(new DubboGenericInvoker(5000))
                .build();

        String result = callback.call("{invalid");
        JsonNode root = JacksonUtils.readTree(result);

        assertThat(root.path("code").asText()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void schemaMismatchReturnsValidationError() {
        ToolDescriptor descriptor = descriptor();
        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(new ToolArgsMapper())
                .invoker(new DubboGenericInvoker(5000))
                .build();

        String result = callback.call("{\"value\":123}");
        JsonNode root = JacksonUtils.readTree(result);

        assertThat(root.path("code").asText()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void oversizedInputReturnsValidationError() {
        ToolDescriptor descriptor = descriptor();
        ToolArgsMapper argsMapper = new ToolArgsMapper(JacksonUtils.getDefaultObjectMapper(), 5L);
        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(argsMapper)
                .invoker(new DubboGenericInvoker(5000))
                .build();

        String result = callback.call("{\"value\":\"too-large\"}");
        JsonNode root = JacksonUtils.readTree(result);

        assertThat(root.path("code").asText()).isEqualTo("VALIDATION_ERROR");
    }

    private ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "math.add",
                "Adds two values",
                schema(),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("java.lang.String"),
                        null,
                        null,
                        null
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                null,
                "1.0"
        );
    }

    private ObjectNode schema() {
        ObjectNode schema = JacksonUtils.getDefaultObjectMapper().createObjectNode();
        schema.put("type", "object");
        schema.putArray("required").add("value");
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("value").put("type", "string");
        return schema;
    }
}
