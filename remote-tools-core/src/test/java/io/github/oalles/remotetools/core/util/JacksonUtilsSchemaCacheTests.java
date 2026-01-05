package io.github.oalles.remotetools.core.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonUtilsSchemaCacheTests {

    @Test
    void schemaCacheEvictsBeyondMaxSize() {
        String firstSchema = "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}";
        int maxSize = 5;
        JacksonUtils.configureSchemaCacheMaxSize(maxSize);

        try {
            JacksonUtils.parseSchemaWithCache(firstSchema);
            for (int i = 0; i < maxSize + 10; i++) {
                String schema = "{\"type\":\"object\",\"properties\":{\"field" + i + "\":{\"type\":\"string\"}}}";
                for (int j = 0; j < 3; j++) {
                    JacksonUtils.parseSchemaWithCache(schema);
                }
            }

            assertThat(JacksonUtils.schemaCacheSize()).isLessThanOrEqualTo(maxSize);
            assertThat(JacksonUtils.isSchemaCached(firstSchema)).isFalse();
        } finally {
            JacksonUtils.configureSchemaCacheMaxSize(256);
        }
    }
}
