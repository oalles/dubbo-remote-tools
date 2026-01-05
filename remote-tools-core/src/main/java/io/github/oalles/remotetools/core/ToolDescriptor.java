package io.github.oalles.remotetools.core;

import com.fasterxml.jackson.databind.JsonNode;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Canonical semantic description of a tool published by a provider.
 * Includes schemas, invocation hints, exposure policy, and optional tags/version.
 */
public record ToolDescriptor(
        String toolName,
        String description,
        JsonNode inputSchema,
        @Nullable JsonNode outputSchema,
        @Nullable InvokeInfo invoke,
        Policy policy,
        @Nullable List<String> tags,
        @Nullable String version
) {
    /**
     * Invocation hints for remote execution (interface, method, and param types).
     */
    public record InvokeInfo(
            String interfaceName,
            String methodName,
            List<String> paramTypes,
            @Nullable String group,
            @Nullable String version,
            @Nullable Integer timeoutMs
    ) {
    }

    /**
     * Exposure policy that guides consumers when deciding to surface a tool to LLMs.
     */
    public record Policy(boolean exposeToLlm) {
        /**
         * Default policy for new tools (exposed is false).
         */
        public static Policy exposedByDefault() {
            return new Policy(false);
        }
    }
}
