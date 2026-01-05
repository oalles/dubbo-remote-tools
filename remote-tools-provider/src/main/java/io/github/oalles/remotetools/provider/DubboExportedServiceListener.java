package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.Digests;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import org.apache.dubbo.config.spring.ServiceBean;
import org.apache.dubbo.config.spring.context.event.ServiceBeanExportedEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.PatternSyntaxException;

/**
 * Listens to Dubbo export events, generates tool catalogs, and publishes them.
 */
public final class DubboExportedServiceListener implements ApplicationListener<ServiceBeanExportedEvent> {
    private static final Logger logger = LoggerFactory.getLogger(DubboExportedServiceListener.class);

    private final ToolCatalogGenerator generator;
    private final ToolCatalogPublisher publisher;
    private final ToolProviderRegistrar registrar;
    private final ToolCatalogCodec codec;
    private final Environment environment;
    private final ToolCatalogState catalogState;
    private final String dataIdPattern;
    private final String nacosGroup;
    private final String discoveryServiceName;
    private final String protocolVersion;
    private final String providerEnv;
    private final String providerNamespace;
    private final List<String> allowPatterns;
    private final List<String> allowedPackagePrefixes;

    private final Map<String, Map<String, ToolDescriptor>> toolsByApp = new ConcurrentHashMap<>();
    private final Map<String, String> digestByApp = new ConcurrentHashMap<>();

    public DubboExportedServiceListener(
            ToolCatalogGenerator generator,
            ToolCatalogPublisher publisher,
            ToolProviderRegistrar registrar,
            ToolCatalogCodec codec,
            Environment environment,
            ToolCatalogState catalogState,
            String dataIdPattern,
            String nacosGroup,
            String discoveryServiceName,
            String protocolVersion,
            @Nullable String providerEnv,
            @Nullable String providerNamespace,
            @Nullable List<String> allowPatterns,
            @Nullable List<String> allowedPackagePrefixes
    ) {
        this.generator = generator;
        this.publisher = publisher;
        this.registrar = registrar;
        this.codec = codec;
        this.environment = environment;
        this.catalogState = catalogState;
        this.dataIdPattern = dataIdPattern;
        this.nacosGroup = nacosGroup;
        this.discoveryServiceName = discoveryServiceName;
        this.protocolVersion = protocolVersion;
        this.providerEnv = providerEnv;
        this.providerNamespace = providerNamespace;
        this.allowPatterns = allowPatterns == null ? List.of() : List.copyOf(allowPatterns);
        this.allowedPackagePrefixes = allowedPackagePrefixes == null ? List.of() : List.copyOf(allowedPackagePrefixes);
    }

    @Override
    public void onApplicationEvent(ServiceBeanExportedEvent event) {
        ExportedServiceInfo serviceInfo = buildServiceInfo(event);
        if (serviceInfo == null) {
            return;
        }
        List<ToolDescriptor> newTools = generator.generateForExportedService(serviceInfo);
        if (newTools.isEmpty()) {
            return;
        }
        List<ToolDescriptor> allowedTools = filterAllowedTools(serviceInfo, newTools);
        if (allowedTools.isEmpty()) {
            unpublishIfNeeded(serviceInfo.appName());
            return;
        }
        Map<String, ToolDescriptor> toolMap = toolsByApp.computeIfAbsent(serviceInfo.appName(), key -> new ConcurrentHashMap<>());
        for (ToolDescriptor descriptor : allowedTools) {
            ToolDescriptor existing = toolMap.putIfAbsent(descriptor.toolName(), descriptor);
            if (existing != null) {
                logger.error("Duplicate toolName '{}' detected for app '{}'; keeping existing entry", descriptor.toolName(), serviceInfo.appName());
            }
        }
        publishIfChanged(serviceInfo.appName(), toolMap.values().stream().toList());
    }

    private void unpublishIfNeeded(String appName) {
        boolean hadPublication = toolsByApp.containsKey(appName) || digestByApp.containsKey(appName);
        if (!hadPublication) {
            return;
        }
        String dataId = dataIdPattern.replace("{appName}", appName);
        publisher.delete(dataId, nacosGroup);
        registrar.unregister(discoveryServiceName, nacosGroup, dataId);
        toolsByApp.remove(appName);
        digestByApp.remove(appName);
        catalogState.clear();
        logger.info("Unpublished tool catalog for app {} because no allowed tools remain", appName);
    }

    private void publishIfChanged(String appName, List<ToolDescriptor> tools) {
        String dataId = dataIdPattern.replace("{appName}", appName);
        ToolCatalogDocument draft = new ToolCatalogDocument(
                protocolVersion,
                new ToolCatalogDocument.ProviderInfo(appName, providerEnv, providerNamespace),
                Collections.unmodifiableList(new ArrayList<>(tools)),
                "",
                Instant.now()
        );
        String digest = Digests.sha256Hex(codec.write(draft));
        String previousDigest = digestByApp.put(appName, digest);
        if (digest.equals(previousDigest)) {
            logger.debug("Tool catalog unchanged for app '{}'", appName);
            return;
        }
        ToolCatalogDocument finalDoc = new ToolCatalogDocument(
                draft.protocolVersion(),
                draft.provider(),
                draft.tools(),
                digest,
                draft.generatedAt()
        );
        publisher.publish(dataId, nacosGroup, finalDoc);
        registrar.register(discoveryServiceName, nacosGroup, dataId, finalDoc);
        catalogState.update(finalDoc);
    }

    private @Nullable ExportedServiceInfo buildServiceInfo(ServiceBeanExportedEvent event) {
        ServiceBean<?> serviceBean = event.getServiceBean();
        if (serviceBean == null) {
            return null;
        }
        Class<?> interfaceClass = serviceBean.getInterfaceClass();
        Object impl = serviceBean.getRef();
        if (interfaceClass == null || impl == null) {
            logger.warn("Unable to resolve interface or implementation for exported service {}", serviceBean.getBeanName());
            return null;
        }
        String appName = resolveAppName(serviceBean);
        return new ExportedServiceInfo(
                appName,
                interfaceClass,
                impl,
                nullIfEmpty(serviceBean.getGroup()),
                nullIfEmpty(serviceBean.getVersion())
        );
    }

    private String resolveAppName(ServiceBean<?> serviceBean) {
        String appName = nullIfEmpty(serviceBean.getApplication() == null ? null : serviceBean.getApplication().getName());
        if (!StringUtils.hasText(appName)) {
            appName = environment.getProperty("spring.application.name", "unknown-app");
        }
        return appName;
    }

    private @Nullable String nullIfEmpty(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }

    private List<ToolDescriptor> filterAllowedTools(ExportedServiceInfo serviceInfo, List<ToolDescriptor> tools) {
        String interfacePackage = serviceInfo.interfaceClass().getPackageName();
        boolean packageAllowed = allowedPackagePrefixes.stream()
                .filter(StringUtils::hasText)
                .anyMatch(prefix -> interfacePackage.equals(prefix) || interfacePackage.startsWith(prefix + "."));
        boolean appAllowed = matchesAnyPattern(allowPatterns, serviceInfo.appName());
        List<ToolDescriptor> allowed = new ArrayList<>();
        for (ToolDescriptor descriptor : tools) {
            boolean explicitlyExposed = descriptor.policy().exposeToLlm();
            boolean toolAllowed = matchesAnyPattern(allowPatterns, descriptor.toolName());

            // Decide if the tool is logically allowed by config
            boolean allowedByConfig = explicitlyExposed || packageAllowed || appAllowed || toolAllowed;

            if (allowedByConfig) {
                if (explicitlyExposed) {
                    // already explicit, keep original descriptor untouched
                    allowed.add(descriptor);
                } else {
                    // create a new descriptor that is identical but with policy.exposeToLlm = true
                    ToolDescriptor.InvokeInfo invoke = descriptor.invoke();
                    ToolDescriptor.Policy policyTrue = new ToolDescriptor.Policy(true);

                    ToolDescriptor newDesc = new ToolDescriptor(
                            descriptor.toolName(),
                            descriptor.description(),
                            descriptor.inputSchema(),
                            descriptor.outputSchema(),
                            invoke,
                            policyTrue,
                            descriptor.tags(),
                            descriptor.version()
                    );

                    // Optional: log that we changed the policy for visibility
                    logger.info("Publishing tool {} for app {} with exposeToLlm=true (matched allowlist/package/app)",
                            descriptor.toolName(), serviceInfo.appName());

                    allowed.add(newDesc);
                }
            }
        }
        return allowed;
    }


    private boolean matchesAnyPattern(@Nullable List<String> patterns, @Nullable String value) {
        if (patterns == null || patterns.isEmpty() || value == null) {
            return false;
        }
        for (String pattern : patterns) {
            if (!StringUtils.hasText(pattern)) {
                continue;
            }
            if (matchesPattern(pattern, value)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPattern(String pattern, String value) {
        String regex = pattern;
        if (pattern.contains("*") || pattern.contains("?")) {
            regex = globToRegex(pattern);
        }
        try {
            return value.matches(regex);
        } catch (PatternSyntaxException ex) {
            logger.warn("Invalid allow pattern '{}': {}", pattern, ex.getMessage());
            return false;
        }
    }

    private String globToRegex(String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < pattern.length(); i++) {
            char ch = pattern.charAt(i);
            switch (ch) {
                case '*':
                    regex.append(".*");
                    break;
                case '?':
                    regex.append('.');
                    break;
                case '.':
                case '\\':
                case '+':
                case '(':
                case ')':
                case '^':
                case '$':
                case '{':
                case '}':
                case '[':
                case ']':
                case '|':
                    regex.append('\\').append(ch);
                    break;
                default:
                    regex.append(ch);
                    break;
            }
        }
        return regex.append('$').toString();
    }
}
