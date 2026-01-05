package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * In-memory catalog of tool descriptors grouped by provider application.
 */
public final class RemoteToolCatalog {
    private static final Logger logger = LoggerFactory.getLogger(RemoteToolCatalog.class);

    private final Map<String, Map<String, ToolDescriptor>> toolsByProviderApp = new HashMap<>();

    public synchronized void replaceProviderCatalog(String providerApp, ToolCatalogDocument document) {
        removeProvider(providerApp);
        Map<String, ToolDescriptor> toolMap = new HashMap<>();
        Set<String> duplicates = new HashSet<>();
        for (ToolDescriptor descriptor : document.tools()) {
            ToolDescriptor existing = toolMap.putIfAbsent(descriptor.toolName(), descriptor);
            if (existing != null) {
                duplicates.add(descriptor.toolName());
            }
        }
        if (!duplicates.isEmpty()) {
            logger.error(
                    "Duplicate toolName(s) {} detected for provider '{}'; keeping first occurrence",
                    duplicates,
                    providerApp
            );
        }
        toolsByProviderApp.put(providerApp, toolMap);
    }

    public synchronized void removeProvider(String providerApp) {
        toolsByProviderApp.remove(providerApp);
    }

    public synchronized Collection<ToolDescriptor> listAll() {
        List<ToolDescriptor> tools = new ArrayList<>();
        for (Map<String, ToolDescriptor> toolMap : toolsByProviderApp.values()) {
            tools.addAll(toolMap.values());
        }
        return tools;
    }

    public synchronized List<Entry> listAllEntries() {
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<String, Map<String, ToolDescriptor>> entry : toolsByProviderApp.entrySet()) {
            for (ToolDescriptor descriptor : entry.getValue().values()) {
                entries.add(new Entry(entry.getKey(), descriptor));
            }
        }
        return entries;
    }

    public synchronized Optional<ToolDescriptor> findByName(String toolName) {
        ToolDescriptor result = null;
        String provider = null;
        for (Map.Entry<String, Map<String, ToolDescriptor>> entry : toolsByProviderApp.entrySet()) {
            ToolDescriptor descriptor = entry.getValue().get(toolName);
            if (descriptor == null) {
                continue;
            }
            if (result != null) {
                logger.error(
                        "Multiple providers supply toolName '{}' (providers: '{}', '{}'); returning first",
                        toolName,
                        provider,
                        entry.getKey()
                );
                return Optional.of(result);
            }
            result = descriptor;
            provider = entry.getKey();
        }
        return Optional.ofNullable(result);
    }

    public synchronized Optional<String> findProviderForTool(String toolName) {
        String provider = null;
        for (Map.Entry<String, Map<String, ToolDescriptor>> entry : toolsByProviderApp.entrySet()) {
            if (!entry.getValue().containsKey(toolName)) {
                continue;
            }
            if (provider != null) {
                logger.error(
                        "Multiple providers supply toolName '{}' (providers: '{}', '{}'); returning first",
                        toolName,
                        provider,
                        entry.getKey()
                );
                return Optional.of(provider);
            }
            provider = entry.getKey();
        }
        return Optional.ofNullable(provider);
    }

    /**
     * Provider-scoped catalog entry.
     */
    public record Entry(String providerApp, ToolDescriptor descriptor) {
    }
}
