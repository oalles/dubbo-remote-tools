package io.github.oalles.remotetools.provider.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Nacos connectivity settings for provider-side publishing.
 */
@ConfigurationProperties(prefix = "remote-tools.provider.nacos")
public record RemoteToolsNacosProperties(
        @DefaultValue("127.0.0.1:8848") String serverAddr,
        @DefaultValue("") String namespace,
        @DefaultValue("DEFAULT_GROUP") String group
) {
}
