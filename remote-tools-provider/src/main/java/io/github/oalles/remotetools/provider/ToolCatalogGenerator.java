package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.ToolDescriptor;

import java.util.List;

/**
 * Generates tool descriptors for an exported Dubbo service.
 */
public interface ToolCatalogGenerator {
    /**
     * Generate tool descriptors for a single exported service.
     */
    List<ToolDescriptor> generateForExportedService(ExportedServiceInfo serviceInfo);
}
