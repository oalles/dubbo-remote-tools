package io.github.oalles.remotetools.stub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ToolArgsMapperTests {

    @Test
    void mapUsesJsonStringForSingleArgWhenConfigured() {
        ObjectMapper mapper = JacksonUtils.getDefaultObjectMapper();
        ToolArgsMapper argsMapper = new ToolArgsMapper(mapper, 65536L, true);

        JsonNode schema = JacksonUtils.readTree(
                "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}"
        );
        ToolDescriptor.InvokeInfo invokeInfo = new ToolDescriptor.InvokeInfo(
                "com.example.Service",
                "method",
                List.of("com.example.MyDto"),
                null,
                null,
                null
        );
        ToolDescriptor descriptor = new ToolDescriptor(
                "tool.test",
                "Test tool",
                schema,
                null,
                invokeInfo,
                ToolDescriptor.Policy.exposedByDefault(),
                null,
                null
        );

        Object[] args = argsMapper.map("{\"name\":\"Alice\"}", descriptor);

        assertThat(args).hasSize(1);
        assertThat(args[0]).isInstanceOf(String.class);

        JsonNode parsed = JacksonUtils.readTree((String) args[0]);
        assertThat(parsed.isTextual()).isTrue();
        assertThat(parsed.asText()).isEqualTo("Alice");
    }
}
