package io.github.oalles.remotetools.stub.util;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ToolContext;

import java.util.Map;

/**
 * Strategy for converting a ToolContext into RPC attachments (string values only).
 * Implementations must be thread-safe and return a non-null map.
 */
@FunctionalInterface
public interface ToolContextToAttachmentsConverter {
    Map<String, String> convert(@Nullable ToolContext toolContext);
}
