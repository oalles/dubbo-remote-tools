package io.github.oalles.remotetools.stub.util;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Type;

/**
 * Strategy for converting a tool invocation result into the serialized string returned by ToolCallback.
 * Implementations must be thread-safe.
 */
public interface ToolResultConverter {
    /**
     * Convert an invocation result to a serialized string suitable for the ToolCallback contract.
     *
     * @param result the raw result from the remote invocation (may be null)
     * @param returnType optional Type (may be null) that can be used to guide conversion
     * @return serialized string (for example, JSON)
     */
    String convert(@Nullable Object result, @Nullable Type returnType);
}
