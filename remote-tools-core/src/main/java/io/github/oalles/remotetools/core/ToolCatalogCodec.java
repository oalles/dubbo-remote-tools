package io.github.oalles.remotetools.core;

/**
 * Serialization contract for tool catalogs.
 */
public interface ToolCatalogCodec {
    /**
     * Serialize the catalog document into JSON.
     */
    String write(ToolCatalogDocument doc);

    /**
     * Parse a catalog document from JSON.
     */
    ToolCatalogDocument read(String json);
}
