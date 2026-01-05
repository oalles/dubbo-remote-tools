package io.github.oalles.remotetools.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.oalles.remotetools.core.util.JacksonUtils;

/**
 * Jackson-based {@link ToolCatalogCodec} with deterministic ordering via shared mapper settings.
 */
public final class JacksonToolCatalogCodec implements ToolCatalogCodec {

    private final ObjectMapper objectMapper;

    public JacksonToolCatalogCodec() {
        this.objectMapper = JacksonUtils.getDefaultObjectMapper();
    }

    public JacksonToolCatalogCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String write(ToolCatalogDocument doc) {
        try {
            return objectMapper.writeValueAsString(doc);
        } catch (JsonProcessingException ex) {
            throw new ToolCatalogException("Failed to serialize tool catalog", ex);
        }
    }

    @Override
    public ToolCatalogDocument read(String json) {
        try {
            return objectMapper.readValue(json, ToolCatalogDocument.class);
        } catch (JsonProcessingException ex) {
            throw new ToolCatalogException("Failed to parse tool catalog", ex);
        }
    }
}
