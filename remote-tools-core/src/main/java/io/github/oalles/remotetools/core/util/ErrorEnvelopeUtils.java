package io.github.oalles.remotetools.core.util;

import io.github.oalles.remotetools.core.RemoteToolsErrorEnvelope;
import io.github.oalles.remotetools.core.ToolDescriptor;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Helper to build a RemoteToolsErrorEnvelope JSON safely.
 */
public final class ErrorEnvelopeUtils {
    private ErrorEnvelopeUtils() {
    }

    /**
     * Build a validation error envelope with a {@code VALIDATION_ERROR} code.
     */
    public static String validationErrorEnvelope(@Nullable String message, @Nullable ToolDescriptor descriptor) {
        ToolDescriptor.InvokeInfo invokeInfo = descriptor == null ? null : descriptor.invoke();
        Map<String, Object> upstream = Map.of(
                "service", invokeInfo == null ? "unknown" : invokeInfo.interfaceName(),
                "method", invokeInfo == null ? "unknown" : invokeInfo.methodName()
        );
        String resolvedMessage = (message == null || message.isBlank())
                ? "Tool input validation failed"
                : message;
        RemoteToolsErrorEnvelope envelope = new RemoteToolsErrorEnvelope(
                "VALIDATION_ERROR",
                resolvedMessage,
                false,
                null,
                upstream
        );
        try {
            return JacksonUtils.toJson(envelope);
        } catch (Exception jsonEx) {
            return "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Tool input validation failed\"}";
        }
    }

    public static String toErrorEnvelopeJson(Exception ex, @Nullable ToolDescriptor descriptor) {
        ToolDescriptor.InvokeInfo invokeInfo = descriptor == null ? null : descriptor.invoke();
        Map<String, Object> upstream = Map.of(
                "service", invokeInfo == null ? "unknown" : invokeInfo.interfaceName(),
                "method", invokeInfo == null ? "unknown" : invokeInfo.methodName()
        );
        RemoteToolsErrorEnvelope envelope = new RemoteToolsErrorEnvelope(
                "UPSTREAM_ERROR",
                ex.getMessage() == null ? "Remote tool invocation failed" : ex.getMessage(),
                false,
                Map.of("exception", ex.getClass().getName()),
                upstream
        );
        try {
            return JacksonUtils.toJson(envelope);
        } catch (Exception jsonEx) {
            return "{\"code\":\"UPSTREAM_ERROR\",\"message\":\"Remote tool invocation failed\"}";
        }
    }
}
