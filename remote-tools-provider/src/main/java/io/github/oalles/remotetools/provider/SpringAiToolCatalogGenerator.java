package io.github.oalles.remotetools.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.oalles.remotetools.core.SpringAiUtils;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * ToolDescriptor generator that uses Spring AI callbacks.
 *
 * - Uses streams to filter @Tool methods.
 * - Uses shared JacksonUtils configuration for schema parsing.
 * - Caches JSON schema parsing to avoid repeated reads.
 * - Publishes paramTypes and Dubbo group/version when available.
 */
public final class SpringAiToolCatalogGenerator implements ToolCatalogGenerator {
    private static final Logger logger = LoggerFactory.getLogger(SpringAiToolCatalogGenerator.class);

    public SpringAiToolCatalogGenerator() {
        this(JacksonUtils.getDefaultObjectMapper());
    }

    public SpringAiToolCatalogGenerator(ObjectMapper objectMapper) {
        Objects.requireNonNull(objectMapper);
    }

    @Override
    public List<ToolDescriptor> generateForExportedService(ExportedServiceInfo serviceInfo) {
        Object implBean = serviceInfo.implBean();
        if (implBean == null) {
            logger.debug("Service {} has null implBean, skipping tool generation", serviceInfo.appName());
            return Collections.emptyList();
        }

        // Filter @Tool methods; return empty list if none are found.
        List<Method> toolMethods = Stream.of(implBean.getClass().getMethods())
                .filter(m -> m.getAnnotation(Tool.class) != null)
                .collect(Collectors.toList());

        if (toolMethods.isEmpty()) {
            logger.debug("No @Tool annotated methods found on class {}, skipping tool generation",
                    implBean.getClass().getName());
            return Collections.emptyList();
        }

        Map<String, ToolCallback> callbacksByName = SpringAiUtils.buildCallbackIndex(implBean);

        // Convert each tool method to a ToolDescriptor when applicable.
        return toolMethods.stream()
                .map(method -> buildDescriptorIfApplicable(serviceInfo, method, callbacksByName))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private @Nullable ToolDescriptor buildDescriptorIfApplicable(
            ExportedServiceInfo serviceInfo,
            Method method,
            Map<String, ToolCallback> callbacksByName
    ) {
        Tool toolAnnotation = method.getAnnotation(Tool.class);
        if (toolAnnotation == null) {
            return null; // usually filtered, but keep a defensive check
        }

        List<String> tags = buildTags(method);

        String toolName = resolveToolName(toolAnnotation, method);
        ToolCallback callback = callbacksByName.get(toolName);
        if (callback == null) {
            logger.warn("Tool callback not found for {} on {}", toolName, method.getDeclaringClass().getName());
            return null;
        }

        if (!hasInterfaceMethod(serviceInfo.interfaceClass(), method)) {
            logger.warn("Tool method {} is not declared on interface {}", method, serviceInfo.interfaceClass());
            return null;
        }

        ToolDefinition definition = callback.getToolDefinition();
        JsonNode inputSchema = JacksonUtils.parseSchemaWithCache(definition.inputSchema());
        List<String> paramTypeNames = resolveParamTypeNames(serviceInfo.interfaceClass(), method);

        return new ToolDescriptor(
                toolName,
                definition.description(),
                inputSchema,
                null,
                new ToolDescriptor.InvokeInfo(
                        serviceInfo.interfaceClass().getName(),
                        method.getName(),
                        Collections.unmodifiableList(paramTypeNames),
                        serviceInfo.dubboGroup(),
                        serviceInfo.dubboVersion(),
                        null
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                tags.isEmpty() ? null : Collections.unmodifiableList(tags),
                null
        );
    }

    private String resolveToolName(Tool toolAnnotation, Method method) {
        String name = toolAnnotation.name();
        return (name == null || name.isBlank()) ? method.getName() : name;
    }

    private List<String> buildTags(Method method) {
        List<String> tags = Stream.of(method.getParameterTypes())
                .anyMatch(pt -> pt.getName().equals("org.springframework.ai.chat.model.ToolContext"))
                ? List.of("requires-tool-context")
                : Collections.emptyList();
        return tags;
    }

    private boolean hasInterfaceMethod(Class<?> interfaceClass, Method method) {
        try {
            interfaceClass.getMethod(method.getName(), method.getParameterTypes());
            return true;
        } catch (NoSuchMethodException ex) {
            return false;
        }
    }

    private List<String> resolveParamTypeNames(Class<?> interfaceClass, Method method) {
        Method interfaceMethod = method;
        try {
            interfaceMethod = interfaceClass.getMethod(method.getName(), method.getParameterTypes());
        } catch (NoSuchMethodException ex) {
            logger.debug(
                    "Method {} not found on interface {}; falling back to implementation signature",
                    method.getName(),
                    interfaceClass.getName()
            );
        }
        return Stream.of(interfaceMethod.getParameterTypes())
                .map(Class::getName)
                .collect(Collectors.toList());
    }
}
