package io.github.oalles.remotetools.provider.starter;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.naming.NamingService;
import io.github.oalles.remotetools.core.JacksonToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.provider.DubboExportedServiceListener;
import io.github.oalles.remotetools.provider.NacosToolCatalogPublisher;
import io.github.oalles.remotetools.provider.NacosToolProviderRegistrar;
import io.github.oalles.remotetools.provider.SpringAiToolCatalogGenerator;
import io.github.oalles.remotetools.provider.ToolCatalogGenerator;
import io.github.oalles.remotetools.provider.ToolCatalogPublisher;
import io.github.oalles.remotetools.provider.ToolCatalogState;
import io.github.oalles.remotetools.provider.ToolProviderRegistrar;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.Properties;

/**
 * Auto-configuration for remote tool catalog publishing on the provider side.
 */
@AutoConfiguration
@EnableConfigurationProperties({RemoteToolsProviderProperties.class, RemoteToolsNacosProperties.class})
@ConditionalOnProperty(prefix = "remote-tools.provider", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RemoteToolsProviderAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ToolCatalogCodec toolCatalogCodec() {
        return new JacksonToolCatalogCodec();
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolCatalogGenerator toolCatalogGenerator() {
        return new SpringAiToolCatalogGenerator();
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolCatalogState toolCatalogState() {
        return new ToolCatalogState();
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigService nacosConfigService(RemoteToolsNacosProperties properties) throws Exception {
        Properties nacosProps = new Properties();
        nacosProps.put("serverAddr", properties.serverAddr());
        if (StringUtils.hasText(properties.namespace())) {
            nacosProps.put("namespace", properties.namespace());
        }
        return NacosFactory.createConfigService(nacosProps);
    }

    @Bean
    @ConditionalOnMissingBean
    public NamingService nacosNamingService(RemoteToolsNacosProperties properties) throws Exception {
        Properties nacosProps = new Properties();
        nacosProps.put("serverAddr", properties.serverAddr());
        if (StringUtils.hasText(properties.namespace())) {
            nacosProps.put("namespace", properties.namespace());
        }
        return NacosFactory.createNamingService(nacosProps);
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolCatalogPublisher toolCatalogPublisher(ConfigService configService, ToolCatalogCodec codec) {
        return new NacosToolCatalogPublisher(configService, codec);
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolProviderRegistrar toolProviderRegistrar(
            NamingService namingService,
            Environment environment,
            RemoteToolsProviderProperties providerProperties
    ) {
        return new NacosToolProviderRegistrar(
                namingService,
                environment,
                providerProperties.advertisedIp(),
                providerProperties.advertisedPort()
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public DubboExportedServiceListener dubboExportedServiceListener(
            ToolCatalogGenerator generator,
            ToolCatalogPublisher publisher,
            ToolProviderRegistrar registrar,
            ToolCatalogCodec codec,
            Environment environment,
            ToolCatalogState state,
            RemoteToolsProviderProperties providerProperties,
            RemoteToolsNacosProperties nacosProperties
    ) {
        return new DubboExportedServiceListener(
                generator,
                publisher,
                registrar,
                codec,
                environment,
                state,
                providerProperties.dataIdPattern(),
                nacosProperties.group(),
                providerProperties.discoveryServiceName(),
                providerProperties.protocolVersion(),
                providerProperties.env(),
                providerProperties.namespace(),
                providerProperties.allow(),
                providerProperties.allowedPackagePrefixes()
        );
    }

    @Bean
    @ConditionalOnClass(name = "org.springframework.web.bind.annotation.RestController")
    @ConditionalOnMissingBean
    public ToolCatalogEndpointController toolCatalogEndpointController(
            ToolCatalogState state,
            ToolCatalogCodec codec
    ) {
        return new ToolCatalogEndpointController(state, codec);
    }
}
