package io.github.oalles.remotetools.stub.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ToolInputUtilsTests {

    private final ObjectMapper mapper = JacksonUtils.getDefaultObjectMapper();

    @Test
    void parseToolInputReturnsEmptyObjectForNull() {
        JsonNode node = ToolInputUtils.parseToolInput(mapper, null);

        assertThat(node.isObject()).isTrue();
        assertThat(node.size()).isZero();
    }

    @Test
    void resolveSingleArgUsesArrayFirstItem() {
        JsonNode root = mapper.createArrayNode().add(1).add(2);
        JsonNode schema = mapper.createObjectNode();

        JsonNode resolved = ToolInputUtils.resolveSingleArg(root, schema);

        assertThat(resolved.asInt()).isEqualTo(1);
    }

    @Test
    void resolveSingleArgUsesSchemaPropertyOrder() {
        ObjectNode schema = mapper.createObjectNode();
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("first");
        properties.putObject("second");

        ObjectNode root = mapper.createObjectNode();
        root.put("second", 2);
        root.put("first", 1);

        JsonNode resolved = ToolInputUtils.resolveSingleArg(root, schema);

        assertThat(resolved.asInt()).isEqualTo(1);
    }

    @Test
    void resolveInputNamesIncludesSchemaAndPayload() {
        ObjectNode schema = mapper.createObjectNode();
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("first");
        properties.putObject("second");

        ObjectNode root = mapper.createObjectNode();
        root.put("third", 3);

        List<String> names = ToolInputUtils.resolveInputNames(schema, root);

        assertThat(names).containsExactly("first", "second", "third");
    }
}
