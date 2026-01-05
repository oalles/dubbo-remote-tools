package io.github.oalles.remotetools.stub.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

/**
 * Utility methods used by ToolArgsMapper: safe parse, resolve single arg,
 * resolve ordered input names.
 */
public final class ToolInputUtils {
    private static final ConcurrentMap<String, JsonSchema> SCHEMA_CACHE = new ConcurrentHashMap<>();

    private ToolInputUtils() {
    }

    public static JsonNode parseToolInput(ObjectMapper mapper, @Nullable String toolInput) {
        if (toolInput == null || toolInput.isBlank()) {
            return mapper.createObjectNode();
        }
        try {
            return mapper.readTree(toolInput);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid tool input JSON", ex);
        }
    }

    public static JsonNode resolveSingleArg(JsonNode root, JsonNode schema) {
        if (root.isArray() && root.size() > 0) {
            return root.get(0);
        }
        if (!root.isObject()) {
            return root;
        }
        List<String> orderedNames = resolveInputNames(schema, root);
        if (!orderedNames.isEmpty()) {
            String name = orderedNames.get(0);
            if (root.has(name)) {
                return root.get(name);
            }
        }
        if (root.size() == 1) {
            return root.elements().next();
        }
        return root;
    }

    public static List<String> resolveInputNames(JsonNode schema, JsonNode root) {
        LinkedHashSet<String> ordered = new LinkedHashSet<>();
        JsonNode properties = schema.path("properties");
        if (properties.isObject()) {
            properties.fieldNames().forEachRemaining(ordered::add);
        }
        if (root.isObject()) {
            root.fieldNames().forEachRemaining(ordered::add);
        }
        return ordered.isEmpty() ? List.of() : new ArrayList<>(ordered);
    }

    public static List<String> validateAgainstSchema(ObjectMapper mapper, String toolInput, @Nullable JsonNode schemaNode) {
        if (schemaNode == null || schemaNode.isEmpty()) {
            return Collections.emptyList();
        }
        JsonNode instance = parseToolInput(mapper, toolInput);
        String schemaText = schemaNode.toString();
        JsonSchema schema = SCHEMA_CACHE.computeIfAbsent(schemaText, schemaValue -> {
            JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7);
            return factory.getSchema(schemaValue);
        });
        Set<ValidationMessage> msgs = schema.validate(instance);
        if (msgs.isEmpty()) {
            return Collections.emptyList();
        }
        return msgs.stream().map(ValidationMessage::getMessage).collect(Collectors.toList());
    }

    public static boolean exceedsMaxSize(@Nullable String toolInput, long maxSizeBytes) {
        if (maxSizeBytes <= 0 || toolInput == null || toolInput.isBlank()) {
            return false;
        }
        return toolInput.getBytes(StandardCharsets.UTF_8).length > maxSizeBytes;
    }
}
