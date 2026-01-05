package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.ToolCatalogDocument;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tracks the latest published tool catalog for the local provider.
 */
public final class ToolCatalogState {
    private final AtomicReference<ToolCatalogDocument> latest = new AtomicReference<>();

    public void update(ToolCatalogDocument document) {
        latest.set(document);
    }

    public Optional<ToolCatalogDocument> latest() {
        return Optional.ofNullable(latest.get());
    }

    /**
     * Clear the latest published catalog state.
     */
    public void clear() {
        latest.set(null);
    }
}
