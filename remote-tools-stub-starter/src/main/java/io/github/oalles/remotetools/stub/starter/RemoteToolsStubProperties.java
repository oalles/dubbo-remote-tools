package io.github.oalles.remotetools.stub.starter;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for the stub (consumer) runtime.
 */
@ConfigurationProperties(prefix = "remote-tools.stub")
public record RemoteToolsStubProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("remote-tools-provider") String discoveryServiceName,
        @DefaultValue("5000") int defaultTimeoutMs,
        @DefaultValue("3000") long configTimeoutMs,
        @DefaultValue("65536") long maxToolInputSizeBytes,
        @DefaultValue("256") int schemaCacheMaxSize,
        @Nullable CatalogProperties catalog
) {
    public RemoteToolsStubProperties {
        if (catalog == null) {
            catalog = new CatalogProperties(null);
        }
    }

    /**
     * Catalog subscription settings.
     */
    public record CatalogProperties(@Nullable SubscriberProperties subscriber) {
        public CatalogProperties {
            if (subscriber == null) {
                subscriber = new SubscriberProperties(2);
            }
        }
    }

    /**
     * Subscriber executor settings.
     */
    public record SubscriberProperties(@DefaultValue("2") int executorThreads) {
    }
}
