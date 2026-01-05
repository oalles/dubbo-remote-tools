package io.github.oalles.remotetools.provider;

import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/**
 * Registers providers and catalog metadata in Nacos Naming.
 */
public final class NacosToolProviderRegistrar implements ToolProviderRegistrar {
    private static final Logger logger = LoggerFactory.getLogger(NacosToolProviderRegistrar.class);

    private final NamingService namingService;
    private final Environment environment;
    private final String advertisedIp;
    private final Integer advertisedPort;

    public NacosToolProviderRegistrar(
            NamingService namingService,
            Environment environment,
            String advertisedIp,
            Integer advertisedPort
    ) {
        this.namingService = namingService;
        this.environment = environment;
        this.advertisedIp = advertisedIp;
        this.advertisedPort = advertisedPort;
    }

    @Override
    public void register(String serviceName, String group, String dataId, ToolCatalogDocument document) {
        Instance instance = new Instance();
        instance.setIp(resolveIp());
        instance.setPort(resolvePort());
        instance.setMetadata(buildMetadata(dataId, group, document));
        try {
            namingService.registerInstance(serviceName, group, instance);
            logger.info("Registered remote tools provider in Nacos naming serviceName={} group={} ip={} port={}",
                    serviceName, group, instance.getIp(), instance.getPort());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to register provider in Nacos naming", ex);
        }
    }

    @Override
    public void unregister(String serviceName, String group, String dataId) {
        String ip = resolveIp();
        int port = resolvePort();
        try {
            namingService.deregisterInstance(serviceName, group, ip, port);
            logger.info("Unregistered remote tools provider in Nacos serviceName={} group={} ip={} port={}",
                    serviceName, group, ip, port);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to unregister provider in Nacos naming", ex);
        }
    }

    private Map<String, String> buildMetadata(String dataId, String group, ToolCatalogDocument document) {
        Map<String, String> metadata = new HashMap<>();
        metadata.put("remoteTools.app", document.provider().appName());
        metadata.put("tools.catalogRef", group + "/" + dataId);
        metadata.put("tools.digest", document.digest());
        metadata.put("tools.protocolVersion", document.protocolVersion());
        return metadata;
    }

    private String resolveIp() {
        if (StringUtils.hasText(advertisedIp)) {
            return advertisedIp;
        }
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to resolve local IP address", ex);
        }
    }

    private int resolvePort() {
        if (advertisedPort != null) {
            return advertisedPort;
        }
        String port = environment.getProperty("server.port", "8080");
        return Integer.parseInt(port);
    }
}
