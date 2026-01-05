package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.ToolNameUtils;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RemoteToolCallbackProviderRefreshTests {

    @Test
    void refreshFromCatalogBuildsRemoteDubboCallbacks() {
        ToolDescriptor descriptor = new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                JacksonUtils.getDefaultObjectMapper().createObjectNode().put("type", "object"),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("com.example.AddRequest"),
                        null,
                        null,
                        null
                ),
                new ToolDescriptor.Policy(true),
                List.of("math"),
                "1.0"
        );

        ToolCatalogDocument document = new ToolCatalogDocument(
                "1",
                new ToolCatalogDocument.ProviderInfo("providerA", "local", "default"),
                List.of(descriptor),
                "digest",
                Instant.parse("2024-01-01T00:00:00Z")
        );

        RemoteToolCatalog catalog = new RemoteToolCatalog();
        catalog.replaceProviderCatalog("providerA", document);

        RemoteToolCallbackProvider provider = new RemoteToolCallbackProvider(
                new ToolArgsMapper(),
                new DubboGenericInvoker(5000)
        );

        provider.refreshFromCatalog(catalog);

        ToolCallback[] callbacks = provider.getToolCallbacks();
        assertThat(callbacks).hasSize(1);
        assertThat(callbacks[0]).isInstanceOf(RemoteDubboToolCallback.class);
        assertThat(callbacks[0].getToolDefinition().name()).isEqualTo("providerA" + ToolNameUtils.SEPARATOR + "math.add");
    }
}
