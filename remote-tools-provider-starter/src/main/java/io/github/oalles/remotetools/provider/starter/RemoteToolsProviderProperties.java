package io.github.oalles.remotetools.provider.starter;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Configuration properties for provider-side catalog publishing.
 */
@ConfigurationProperties(prefix = "remote-tools.provider")
public record RemoteToolsProviderProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("remote-tools-provider") String discoveryServiceName,
        @DefaultValue("tools-catalog::{appName}") String dataIdPattern,
        @DefaultValue("1") String protocolVersion,
        @Nullable List<String> allow,
        @Nullable List<String> allowedPackagePrefixes,
        @Nullable String env,
        @Nullable String namespace,
        @Nullable String advertisedIp,
        @Nullable Integer advertisedPort
) {
    public RemoteToolsProviderProperties {
        allow = allow == null ? List.of() : List.copyOf(allow);
        allowedPackagePrefixes = allowedPackagePrefixes == null ? List.of() : List.copyOf(allowedPackagePrefixes);
    }
}
