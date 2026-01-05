package io.github.oalles.remotetools.stub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.util.ToolInputUtils;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Maps tool input JSON into RPC argument arrays based on a descriptor schema.
 */
public final class ToolArgsMapper {

    private static final long DEFAULT_MAX_INPUT_BYTES = 65536L;

    private final ObjectMapper objectMapper;
    private final long maxToolInputSizeBytes;
    private final boolean useJsonStringForSingleArg;

    public ToolArgsMapper() {
        this(JacksonUtils.getDefaultObjectMapper(), DEFAULT_MAX_INPUT_BYTES, false);
    }

    public ToolArgsMapper(ObjectMapper objectMapper) {
        this(objectMapper, DEFAULT_MAX_INPUT_BYTES, false);
    }

    public ToolArgsMapper(ObjectMapper objectMapper, long maxToolInputSizeBytes) {
        this(objectMapper, maxToolInputSizeBytes, false);
    }

    public ToolArgsMapper(ObjectMapper objectMapper, long maxToolInputSizeBytes, boolean useJsonStringForSingleArg) {
        this.objectMapper = objectMapper;
        this.maxToolInputSizeBytes = maxToolInputSizeBytes;
        this.useJsonStringForSingleArg = useJsonStringForSingleArg;
    }

    public Object[] map(@Nullable String toolInput, ToolDescriptor descriptor) {
        if (ToolInputUtils.exceedsMaxSize(toolInput, maxToolInputSizeBytes)) {
            throw new ToolInputValidationException(
                    "Tool input exceeds maximum size of " + maxToolInputSizeBytes + " bytes"
            );
        }
        ToolDescriptor.InvokeInfo invokeInfo = descriptor.invoke();
        if (invokeInfo == null) {
            return new Object[0];
        }
        List<String> paramTypes = invokeInfo.paramTypes();
        if (paramTypes.isEmpty()) {
            return new Object[0];
        }
        try {
            List<String> validationErrors = ToolInputUtils.validateAgainstSchema(
                    objectMapper,
                    toolInput == null ? "" : toolInput,
                    descriptor.inputSchema()
            );
            if (!validationErrors.isEmpty()) {
                throw new ToolInputValidationException(
                        "Tool input schema validation failed: " + String.join("; ", validationErrors)
                );
            }
        } catch (IllegalArgumentException ex) {
            throw new ToolInputValidationException("Invalid tool input JSON", ex);
        }
        JsonNode root;
        try {
            root = ToolInputUtils.parseToolInput(objectMapper, toolInput);
        } catch (IllegalArgumentException ex) {
            throw new ToolInputValidationException("Invalid tool input JSON", ex);
        }
        if (paramTypes.size() == 1) {
            JsonNode node = ToolInputUtils.resolveSingleArg(root, descriptor.inputSchema());
            Object value = objectMapper.convertValue(node, Object.class);
            if (useJsonStringForSingleArg) {
                return new Object[]{JacksonUtils.toJson(value)};
            }
            return new Object[]{value};
        }
        Object[] args = new Object[paramTypes.size()];
        if (root.isArray()) {
            for (int i = 0; i < paramTypes.size(); i++) {
                JsonNode node = i < root.size() ? root.get(i) : null;
                args[i] = node == null ? null : objectMapper.convertValue(node, Object.class);
            }
            return args;
        }
        if (root.isObject()) {
            List<String> orderedNames = ToolInputUtils.resolveInputNames(descriptor.inputSchema(), root);
            for (int i = 0; i < paramTypes.size(); i++) {
                String name = i < orderedNames.size() ? orderedNames.get(i) : null;
                JsonNode node = (name != null && root.has(name)) ? root.get(name) : null;
                args[i] = node == null ? null : objectMapper.convertValue(node, Object.class);
            }
            return args;
        }
        return args;
    }
}
