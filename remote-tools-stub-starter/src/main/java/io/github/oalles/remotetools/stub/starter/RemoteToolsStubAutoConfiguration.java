package io.github.oalles.remotetools.stub.starter;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.naming.NamingService;
import io.github.oalles.remotetools.core.JacksonToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.DubboGenericInvoker;
import io.github.oalles.remotetools.stub.NacosProviderDiscoveryService;
import io.github.oalles.remotetools.stub.NacosToolCatalogSubscriberService;
import io.github.oalles.remotetools.stub.RemoteToolCallbackProvider;
import io.github.oalles.remotetools.stub.RemoteToolCatalog;
import io.github.oalles.remotetools.stub.ToolArgsMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Auto-configuration for consuming remote tool catalogs and exposing callbacks.
 */
@AutoConfiguration
@EnableConfigurationProperties({RemoteToolsStubProperties.class, RemoteToolsNacosProperties.class})
@ConditionalOnProperty(prefix = "remote-tools.stub", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RemoteToolsStubAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public RemoteToolCallbackProvider remoteToolCallbackProvider(
            ToolArgsMapper argsMapper,
            DubboGenericInvoker invoker
    ) {
        return new RemoteToolCallbackProvider(argsMapper, invoker);
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolCatalogCodec toolCatalogCodec() {
        return new JacksonToolCatalogCodec();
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
    public RemoteToolCatalog remoteToolCatalog() {
        return new RemoteToolCatalog();
    }

    @Bean
    @ConditionalOnMissingBean
    public DubboGenericInvoker dubboGenericInvoker(RemoteToolsStubProperties properties) {
        return new DubboGenericInvoker(properties.defaultTimeoutMs());
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolArgsMapper toolArgsMapper(RemoteToolsStubProperties properties) {
        JacksonUtils.configureSchemaCacheMaxSize(properties.schemaCacheMaxSize());
        return new ToolArgsMapper(JacksonUtils.getDefaultObjectMapper(), properties.maxToolInputSizeBytes());
    }

    @Bean(destroyMethod = "shutdownNow")
    @ConditionalOnMissingBean(name = "remoteToolsCatalogExecutor")
    public ExecutorService remoteToolsCatalogExecutor(RemoteToolsStubProperties properties) {
        int threads = Math.max(1, properties.catalog().subscriber().executorThreads());
        AtomicInteger count = new AtomicInteger(1);
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable);
            thread.setName("remote-tools-catalog-" + count.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        return Executors.newFixedThreadPool(threads, factory);
    }

    @Bean
    @ConditionalOnMissingBean
    public NacosToolCatalogSubscriberService nacosToolCatalogSubscriberService(
            ConfigService configService,
            ToolCatalogCodec codec,
            RemoteToolCatalog catalog,
            RemoteToolCallbackProvider callbackProvider,
            DubboGenericInvoker invoker,
            RemoteToolsStubProperties properties,
            ExecutorService remoteToolsCatalogExecutor
    ) {
        return new NacosToolCatalogSubscriberService(
                configService,
                codec,
                catalog,
                callbackProvider,
                invoker,
                properties.configTimeoutMs(),
                remoteToolsCatalogExecutor
        );
    }

    @Bean(initMethod = "start")
    @ConditionalOnMissingBean
    public NacosProviderDiscoveryService nacosProviderDiscoveryService(
            NamingService namingService,
            NacosToolCatalogSubscriberService subscriberService,
            RemoteToolCatalog catalog,
            RemoteToolsStubProperties properties,
            RemoteToolsNacosProperties nacosProperties
    ) {
        return new NacosProviderDiscoveryService(
                namingService,
                subscriberService,
                catalog,
                properties.discoveryServiceName(),
                nacosProperties.group()
        );
    }
}
