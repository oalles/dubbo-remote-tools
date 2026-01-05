package io.github.oalles.remotetools.core.util;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonUtilsTests {

    @Test
    void parseSchemaWithCacheReturnsSameInstance() {
        String schemaJson = "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}";

        JsonNode first = JacksonUtils.parseSchemaWithCache(schemaJson);
        JsonNode second = JacksonUtils.parseSchemaWithCache(schemaJson);

        assertThat(second).isSameAs(first);
    }

    @Test
    void parseSchemaWithCacheReturnsEmptyObjectForBlank() {
        JsonNode node = JacksonUtils.parseSchemaWithCache(" ");

        assertThat(node.isObject()).isTrue();
        assertThat(node.size()).isZero();
    }
}
