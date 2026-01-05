package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.ToolCatalogDocument;

/**
 * Publishes or removes tool catalogs from the backing config store.
 */
public interface ToolCatalogPublisher {
    /**
     * Delete a previously published catalog in the backing store.
     */
    void delete(String dataId, String group);

    /**
     * Publish a catalog document in the backing store.
     */
    void publish(String dataId, String group, ToolCatalogDocument document);
}
