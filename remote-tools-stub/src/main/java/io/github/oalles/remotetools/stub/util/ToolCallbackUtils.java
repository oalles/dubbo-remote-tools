package io.github.oalles.remotetools.stub.util;

import io.github.oalles.remotetools.core.SpringAiUtils;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;

import java.util.HashMap;
import java.util.Map;

/**
 * Small helpers for ToolCallback handling.
 */
public final class ToolCallbackUtils {
    private static final Logger logger = LoggerFactory.getLogger(ToolCallbackUtils.class);

    private ToolCallbackUtils() {
    }

    public static Map<String, ToolCallback> buildCallbackIndex(Object toolObject) {
        return SpringAiUtils.buildCallbackIndex(toolObject);
    }

    /**
     * Converts ToolContext.context to RpcContext attachments:
     * - Serializes non-string values to JSON (JacksonUtils.toJson).
     * - Keeps keys as String.
     * - Produces a Map<String,String> that can be set in RpcContext before invoking.
     *
     * Semantics:
     * - These attachments are what the remote provider sees via RpcContext.getContext().getAttachments().
     * - Avoid placing sensitive or escalated data without controls: these values leave the process.
     */
    public static Map<String, String> extractAttachments(@Nullable ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            return Map.of();
        }
        Map<String, String> attachments = new HashMap<>();
        toolContext.getContext().forEach((key, value) -> {
            try {
                String serialized = value instanceof String ? (String) value : JacksonUtils.toJson(value);
                attachments.put(key, serialized);
            } catch (Exception ex) {
                logger.warn("Failed to serialize attachment key {} - skipping", key);
            }
        });
        return attachments;
    }
}
