package io.github.oalles.remotetools.core;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Small Spring AI helpers shared by provider and stub code.
 */
public final class SpringAiUtils {
    private SpringAiUtils() {
    }

    /**
     * Build a {@code ToolCallback} index for a given tool object using Spring AI's
     * {@link MethodToolCallbackProvider}.
     */
    public static Map<String, ToolCallback> buildCallbackIndex(Object toolObject) {
        Objects.requireNonNull(toolObject, "toolObject");
        MethodToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(toolObject)
                .build();
        Map<String, ToolCallback> index = new HashMap<>();
        for (ToolCallback callback : provider.getToolCallbacks()) {
            index.put(callback.getToolDefinition().name(), callback);
        }
        return index;
    }
}
