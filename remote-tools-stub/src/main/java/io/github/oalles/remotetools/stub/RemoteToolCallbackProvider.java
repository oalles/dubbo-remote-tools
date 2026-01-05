package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.stub.util.JacksonToolResultConverter;
import io.github.oalles.remotetools.stub.util.ToolCallbackUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Dynamic {@link ToolCallbackProvider} that rebuilds callbacks from a live catalog.
 */
public final class RemoteToolCallbackProvider implements ToolCallbackProvider {
    private static final Logger logger = LoggerFactory.getLogger(RemoteToolCallbackProvider.class);

    private final ToolArgsMapper argsMapper;
    private final DubboGenericInvoker invoker;
    private final AtomicReference<ToolCallback[]> callbacksRef = new AtomicReference<>(new ToolCallback[0]);

    public RemoteToolCallbackProvider(ToolArgsMapper argsMapper, DubboGenericInvoker invoker) {
        this.argsMapper = argsMapper;
        this.invoker = invoker;
    }

    public void refreshFromCatalog(RemoteToolCatalog catalog) {
        List<ToolCallback> callbacks = new ArrayList<>();
        Map<String, String> providerByToolName = new HashMap<>();
        for (RemoteToolCatalog.Entry entry : catalog.listAllEntries()) {
            ToolDescriptor descriptor = entry.descriptor();
            if (!descriptor.policy().exposeToLlm()) {
                continue;
            }
            String existingProvider = providerByToolName.putIfAbsent(descriptor.toolName(), entry.providerApp());
            if (existingProvider != null) {
                logger.error(
                        "Duplicate toolName '{}' detected across providers '{}' and '{}'; keeping all entries",
                        descriptor.toolName(),
                        existingProvider,
                        entry.providerApp()
                );
            }
            RemoteDubboToolCallback.Builder builder = RemoteDubboToolCallback.builder()
                    .descriptor(descriptor)
                    .argsMapper(argsMapper)
                    .invoker(invoker)
                    .contextConverter(ToolCallbackUtils::extractAttachments)
                    .resultConverter(new JacksonToolResultConverter());
            builder.prefixedToolName(entry.providerApp());
            invoker.registerDescriptorProvider(descriptor, entry.providerApp());
            callbacks.add(builder.build());
        }
        callbacksRef.set(callbacks.toArray(ToolCallback[]::new));
    }

    @Override
    public ToolCallback[] getToolCallbacks() {
        return callbacksRef.get();
    }
}
