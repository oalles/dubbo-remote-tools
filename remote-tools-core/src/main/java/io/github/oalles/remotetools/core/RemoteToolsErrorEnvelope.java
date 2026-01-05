package io.github.oalles.remotetools.core;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Standard error envelope returned by remote tool execution.
 */
public record RemoteToolsErrorEnvelope(
        String code,
        String message,
        boolean retryable,
        @Nullable Map<String, Object> details,
        @Nullable Map<String, Object> upstream
) {
}
