package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.ToolCatalogDocument;

/**
 * Registers provider instances in service discovery with catalog metadata.
 */
public interface ToolProviderRegistrar {
    /**
     * Remove a previously registered provider instance.
     */
    void unregister(String serviceName, String group, String dataId);

    /**
     * Register a provider instance with the catalog metadata.
     */
    void register(String serviceName, String group, String dataId, ToolCatalogDocument document);
}
