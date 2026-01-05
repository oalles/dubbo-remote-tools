package io.github.oalles.remotetools.stub.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Nacos connectivity settings for stub-side discovery and subscriptions.
 */
@ConfigurationProperties(prefix = "remote-tools.stub.nacos")
public record RemoteToolsNacosProperties(
        @DefaultValue("127.0.0.1:8848") String serverAddr,
        @DefaultValue("") String namespace,
        @DefaultValue("DEFAULT_GROUP") String group
) {
}
