package io.github.oalles.remotetools.provider;

import com.alibaba.nacos.api.config.ConfigService;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Nacos Config-backed publisher for tool catalogs.
 */
public final class NacosToolCatalogPublisher implements ToolCatalogPublisher {
    private static final Logger logger = LoggerFactory.getLogger(NacosToolCatalogPublisher.class);

    private final ConfigService configService;
    private final ToolCatalogCodec codec;

    public NacosToolCatalogPublisher(ConfigService configService, ToolCatalogCodec codec) {
        this.configService = configService;
        this.codec = codec;
    }

    @Override
    public void publish(String dataId, String group, ToolCatalogDocument document) {
        String json = codec.write(document);
        try {
            boolean result = configService.publishConfig(dataId, group, json);
            if (!result) {
                logger.warn("Nacos did not confirm publish for dataId={} group={}", dataId, group);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to publish tool catalog to Nacos", ex);
        }
    }

    @Override
    public void delete(String dataId, String group) {
        try {
            boolean result = configService.removeConfig(dataId, group);
            if (!result) {
                logger.warn("Nacos did not confirm delete for dataId={} group={}", dataId, group);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to delete tool catalog from Nacos", ex);
        }
    }
}
