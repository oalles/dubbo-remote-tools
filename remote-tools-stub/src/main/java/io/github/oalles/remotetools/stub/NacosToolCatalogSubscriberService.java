package io.github.oalles.remotetools.stub;

import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

/**
 * Subscribes to Nacos Config catalogs, enriches descriptors, and refreshes callbacks.
 */
public final class NacosToolCatalogSubscriberService {
    private static final Logger logger = LoggerFactory.getLogger(NacosToolCatalogSubscriberService.class);
    private static final String DUBBO_GROUP = "dubbo";
    private static final long DUBBO_CACHE_TTL_SECONDS = 60;

    private final ConfigService configService;
    private final ToolCatalogCodec codec;
    private final RemoteToolCatalog catalog;
    private final RemoteToolCallbackProvider callbackProvider;
    private final DubboGenericInvoker invoker;
    private final long timeoutMs;
    private final ExecutorService catalogExecutor;
    private final Map<String, Subscription> subscriptions = new HashMap<>();
    private final Map<String, CachedDubbo> dubboCache = new ConcurrentHashMap<>();

    public NacosToolCatalogSubscriberService(
            ConfigService configService,
            ToolCatalogCodec codec,
            RemoteToolCatalog catalog,
            RemoteToolCallbackProvider callbackProvider,
            DubboGenericInvoker invoker,
            long timeoutMs,
            ExecutorService catalogExecutor
    ) {
        this.configService = configService;
        this.codec = codec;
        this.catalog = catalog;
        this.callbackProvider = callbackProvider;
        this.invoker = invoker;
        this.timeoutMs = timeoutMs;
        this.catalogExecutor = catalogExecutor;
    }

    public synchronized void subscribe(String providerApp, String dataId, String group) {
        Subscription existing = subscriptions.get(providerApp);
        if (existing != null && existing.dataId.equals(dataId) && existing.group.equals(group)) {
            return;
        }
        if (existing != null) {
            unsubscribe(providerApp);
        }
        Listener listener = new Listener() {
            @Override
            public @Nullable Executor getExecutor() {
                return null;
            }

            @Override
            public void receiveConfigInfo(String configInfo) {
                submitCatalog(providerApp, configInfo);
            }
        };

        Subscription subscription = new Subscription(dataId, group, listener);
        subscriptions.put(providerApp, subscription);
        try {
            configService.addListener(dataId, group, listener);
            String config = configService.getConfig(dataId, group, timeoutMs);
            if (config != null && !config.isBlank()) {
                submitCatalog(providerApp, config);
            }
        } catch (Exception ex) {
            subscriptions.remove(providerApp);
            logger.warn("Failed to subscribe to Nacos config for app {}", providerApp, ex);
        }
    }

    public synchronized void unsubscribe(String providerApp) {
        Subscription subscription = subscriptions.remove(providerApp);
        if (subscription == null) {
            return;
        }
        try {
            configService.removeListener(subscription.dataId, subscription.group, subscription.listener);
        } catch (Exception ex) {
            logger.warn("Failed to remove Nacos listener for app {}", providerApp, ex);
        }

        dubboCache.keySet().removeIf(k -> k.endsWith(":::provider:" + providerApp));
        try {
            invoker.removeReferencesForProvider(providerApp);
        } catch (Exception ex) {
            logger.warn("Failed cleaning dubbo references for provider {}", providerApp, ex);
        }
        catalog.removeProvider(providerApp);
        callbackProvider.refreshFromCatalog(catalog);
    }

    private void submitCatalog(String providerApp, String configInfo) {
        try {
            catalogExecutor.submit(() -> handleCatalog(providerApp, configInfo));
        } catch (RejectedExecutionException ex) {
            logger.warn("Catalog executor rejected update for provider {}", providerApp, ex);
        }
    }

    private synchronized void handleCatalog(String providerApp, String configInfo) {
        if (!subscriptions.containsKey(providerApp)) {
            logger.debug("Ignoring config update for provider {} because no active subscription", providerApp);
            return;
        }
        try {
            ToolCatalogDocument doc = codec.read(configInfo);
            List<ToolDescriptor> enriched = new ArrayList<>(doc.tools().size());
            for (ToolDescriptor descriptor : doc.tools()) {
                enriched.add(enrichDescriptor(providerApp, descriptor));
            }
            ToolCatalogDocument enrichedDoc = new ToolCatalogDocument(
                    doc.protocolVersion(),
                    doc.provider(),
                    Collections.unmodifiableList(enriched),
                    doc.digest(),
                    doc.generatedAt()
            );
            try {
                invoker.removeReferencesForProvider(providerApp);
            } catch (Exception ex) {
                logger.warn("Failed to clean previous Dubbo references for provider {} before catalog replace",
                        providerApp,
                        ex);
            }
            catalog.replaceProviderCatalog(providerApp, enrichedDoc);
            callbackProvider.refreshFromCatalog(catalog);
        } catch (Exception ex) {
            logger.warn("Failed to parse tool catalog for app {}", providerApp, ex);
        }
    }

    /**
     * Use Dubbo metadata only to fill missing invocation details (paramTypes/group/version).
     */
    private ToolDescriptor enrichDescriptor(String providerApp, ToolDescriptor descriptor) {
        ToolDescriptor.InvokeInfo invoke = descriptor.invoke();
        if (invoke == null || invoke.interfaceName().isBlank() || invoke.methodName().isBlank()) {
            return descriptor;
        }
        List<String> paramTypes = invoke.paramTypes();
        boolean needsParamTypes = paramTypes == null || paramTypes.isEmpty();
        boolean needsGroup = invoke.group() == null;
        boolean needsVersion = invoke.version() == null;
        if (!needsParamTypes && !needsGroup && !needsVersion) {
            return descriptor;
        }
        ToolDescriptor.InvokeInfo resolved = resolveInvokeFromDubboConfig(
                providerApp,
                invoke.interfaceName(),
                invoke.methodName()
        );
        if (resolved == null) {
            return descriptor;
        }
        List<String> mergedParamTypes = needsParamTypes && !resolved.paramTypes().isEmpty()
                ? resolved.paramTypes()
                : (paramTypes == null ? List.of() : paramTypes);
        String group = needsGroup ? resolved.group() : invoke.group();
        String version = needsVersion ? resolved.version() : invoke.version();
        return new ToolDescriptor(
                descriptor.toolName(),
                descriptor.description(),
                descriptor.inputSchema(),
                descriptor.outputSchema(),
                new ToolDescriptor.InvokeInfo(
                        invoke.interfaceName(),
                        invoke.methodName(),
                        mergedParamTypes,
                        group,
                        version,
                        invoke.timeoutMs()
                ),
                descriptor.policy(),
                descriptor.tags(),
                descriptor.version()
        );
    }

    private ToolDescriptor.@Nullable InvokeInfo resolveInvokeFromDubboConfig(
            String providerApp,
            String interfaceName,
            String methodName
    ) {
        String dataId = interfaceName + ":::provider:" + providerApp;
        try {
            JsonNode root = loadDubboMetadata(dataId);
            if (root == null) {
                return null;
            }
            List<String> paramTypes = new ArrayList<>();
            JsonNode methods = root.path("methods");
            if (methods.isArray()) {
                for (JsonNode method : methods) {
                    String name = method.path("name").asText(null);
                    if (methodName.equals(name)) {
                        JsonNode types = method.path("parameterTypes");
                        if (types.isArray()) {
                            for (JsonNode type : types) {
                                paramTypes.add(type.asText());
                            }
                        }
                        break;
                    }
                }
            }
            JsonNode parameters = root.path("parameters");
            String group = getTextOrNull(parameters, "group");
            String version = getTextOrNull(parameters, "version");
            return new ToolDescriptor.InvokeInfo(
                    interfaceName,
                    methodName,
                    Collections.unmodifiableList(paramTypes),
                    group,
                    version,
                    null
            );
        } catch (Exception ex) {
            logger.debug(
                    "Failed to resolve Dubbo invocation for {}#{}@{}: {}",
                    interfaceName,
                    methodName,
                    providerApp,
                    ex.toString()
            );
            return null;
        }
    }

    private @Nullable JsonNode loadDubboMetadata(String dataId) throws Exception {
        CachedDubbo cached = dubboCache.get(dataId);
        if (cached != null && !isExpired(cached)) {
            return cached.root;
        }
        String dubboJson = configService.getConfig(dataId, DUBBO_GROUP, timeoutMs);
        if (dubboJson == null || dubboJson.isBlank()) {
            dubboCache.remove(dataId);
            return null;
        }
        JsonNode root = JacksonUtils.readTree(dubboJson);
        dubboCache.put(dataId, new CachedDubbo(root));
        return root;
    }

    private boolean isExpired(CachedDubbo cached) {
        return Instant.now().isAfter(cached.cachedAt.plusSeconds(DUBBO_CACHE_TTL_SECONDS));
    }

    private @Nullable String getTextOrNull(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text;
    }

    private static final class CachedDubbo {
        private final JsonNode root;
        private final Instant cachedAt;

        private CachedDubbo(JsonNode root) {
            this.root = root;
            this.cachedAt = Instant.now();
        }
    }

    private static final class Subscription {
        private final String dataId;
        private final String group;
        private final Listener listener;

        private Subscription(String dataId, String group, Listener listener) {
            this.dataId = dataId;
            this.group = group;
            this.listener = listener;
        }
    }
}
