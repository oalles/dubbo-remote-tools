package io.github.oalles.remotetools.provider;

import org.jspecify.annotations.Nullable;

/**
 * Snapshot of an exported Dubbo service used to generate tool descriptors.
 */
public record ExportedServiceInfo(
        String appName,
        Class<?> interfaceClass,
        Object implBean,
        @Nullable String dubboGroup,
        @Nullable String dubboVersion
) {
}
