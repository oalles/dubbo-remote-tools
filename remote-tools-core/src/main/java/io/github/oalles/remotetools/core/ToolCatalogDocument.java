package io.github.oalles.remotetools.core;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Catalog document published by a provider, containing tool descriptors and metadata.
 */
public record ToolCatalogDocument(
        String protocolVersion,
        ProviderInfo provider,
        List<ToolDescriptor> tools,
        String digest,
        Instant generatedAt
) {
    /**
     * Provider identity metadata included in the published catalog.
     */
    public record ProviderInfo(
            String appName,
            @Nullable String env,
            @Nullable String namespace
    ) {
    }
}
