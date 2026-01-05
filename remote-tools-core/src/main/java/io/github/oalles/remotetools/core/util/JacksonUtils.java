package io.github.oalles.remotetools.core.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.jspecify.annotations.Nullable;

/**
 * Centralized Jackson utilities: default ObjectMapper and safe helpers.
 * Thread-safe, suitable for reuse across modules.
 */
public final class JacksonUtils {
    private static final ObjectMapper DEFAULT_MAPPER = createDefaultObjectMapper();
    private static final int DEFAULT_SCHEMA_CACHE_MAX = 256;
    private static volatile Cache<String, JsonNode> schemaCache = buildSchemaCache(DEFAULT_SCHEMA_CACHE_MAX);

    private JacksonUtils() {
    }

    public static ObjectMapper getDefaultObjectMapper() {
        return DEFAULT_MAPPER;
    }

    private static ObjectMapper createDefaultObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
        mapper.configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true);
        mapper.configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
        return mapper;
    }

    public static JsonNode readTree(String json) {
        try {
            return DEFAULT_MAPPER.readTree(json);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid JSON", ex);
        }
    }

    public static String toJson(Object value) {
        try {
            return DEFAULT_MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to serialize to JSON", ex);
        }
    }

    public static <T> T convertValue(Object from, Class<T> toClass) {
        return DEFAULT_MAPPER.convertValue(from, toClass);
    }

    public static ObjectNode createObjectNode() {
        return DEFAULT_MAPPER.createObjectNode();
    }

    /**
     * Reconfigure the schema cache max size.
     */
    public static void configureSchemaCacheMaxSize(int maxSize) {
        if (maxSize <= 0) {
            return;
        }
        schemaCache = buildSchemaCache(maxSize);
    }

    /**
     * Parse JSON schema strings with a simple cache to avoid repeated parse costs.
     * Returns an empty object node for null/blank inputs.
     */
    public static JsonNode parseSchemaWithCache(@Nullable String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank()) {
            return createObjectNode();
        }
        return schemaCache.get(schemaJson, JacksonUtils::readTree);
    }

    static long schemaCacheSize() {
        schemaCache.cleanUp();
        return schemaCache.estimatedSize();
    }

    static boolean isSchemaCached(String schemaJson) {
        schemaCache.cleanUp();
        return schemaCache.getIfPresent(schemaJson) != null;
    }

    private static Cache<String, JsonNode> buildSchemaCache(int maxSize) {
        return Caffeine.newBuilder().maximumSize(maxSize).build();
    }
}
