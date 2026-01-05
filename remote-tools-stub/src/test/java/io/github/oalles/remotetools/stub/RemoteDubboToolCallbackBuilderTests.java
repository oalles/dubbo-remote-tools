package io.github.oalles.remotetools.stub;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.ErrorEnvelopeUtils;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.dubbo.DubboReferenceFactory;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.dubbo.rpc.service.GenericService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RemoteDubboToolCallbackBuilderTests {

    @Test
    void builderDefaultsUseContextConverterAndResultConverter() throws Exception {
        ToolDescriptor descriptor = descriptor(null);
        ToolArgsMapper argsMapper = new ToolArgsMapper();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);

        when(service.$invoke(eq("add"), any(String[].class), any(Object[].class))).thenAnswer(invocation -> {
            assertThat(RpcContext.getClientAttachment().getAttachment("traceId"))
                    .isEqualTo("trace-123");
            return Map.of("status", "ok");
        });

        primeInvoker(invoker, descriptor.invoke(), reference);

        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(argsMapper)
                .invoker(invoker)
                .build();

        ToolContext toolContext = new ToolContext(Map.of("traceId", "trace-123"));
        String result = callback.call("{\"value\":\"hello\"}", toolContext);

        assertThat(result).isEqualTo(JacksonUtils.toJson(Map.of("status", "ok")));

        ArgumentCaptor<Object[]> argsCaptor = ArgumentCaptor.forClass(Object[].class);
        verify(service).$invoke(eq("add"), any(String[].class), argsCaptor.capture());
        assertThat(argsCaptor.getValue()).containsExactly("hello");

        RpcContext.removeClientAttachment();
    }

    @Test
    void getToolMetadataReturnsDefaultWhenNotConfigured() {
        ToolDescriptor descriptor = descriptor(null);

        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(new ToolArgsMapper())
                .invoker(new DubboGenericInvoker(5000))
                .build();

        ToolMetadata metadata = callback.getToolMetadata();

        assertThat(metadata).isNotNull();
    }

    @Test
    void builderReturnsErrorEnvelopeOnInvokerFailure() throws Exception {
        ToolDescriptor descriptor = descriptor(null);
        ToolArgsMapper argsMapper = new ToolArgsMapper();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);

        RuntimeException failure = new RuntimeException("boom");
        when(service.$invoke(eq("add"), any(String[].class), any(Object[].class))).thenThrow(failure);

        primeInvoker(invoker, descriptor.invoke(), reference);

        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(argsMapper)
                .invoker(invoker)
                .build();

        String result = callback.call("{\"value\":\"hello\"}", new ToolContext(Map.of()));

        assertThat(result).isEqualTo(ErrorEnvelopeUtils.toErrorEnvelopeJson(failure, descriptor));
        RpcContext.removeClientAttachment();
    }

    @Test
    void throwOnErrorRethrowsInvocationFailure() throws Exception {
        ToolDescriptor descriptor = descriptor(null);
        ToolArgsMapper argsMapper = new ToolArgsMapper();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);

        RuntimeException failure = new RuntimeException("boom");
        when(service.$invoke(eq("add"), any(String[].class), any(Object[].class))).thenThrow(failure);

        primeInvoker(invoker, descriptor.invoke(), reference);

        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(argsMapper)
                .invoker(invoker)
                .throwOnError(true)
                .build();

        assertThatThrownBy(() -> callback.call("{\"value\":\"hello\"}", new ToolContext(Map.of())))
                .isInstanceOf(ToolExecutionException.class)
                .hasCause(failure);
        RpcContext.removeClientAttachment();
    }

    @Test
    void missingToolContextThrowsWhenRequired() {
        ToolDescriptor descriptor = descriptor(List.of("requires-tool-context"));
        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(new ToolArgsMapper())
                .invoker(new DubboGenericInvoker(5000))
                .build();

        assertThatThrownBy(() -> callback.call("{\"value\":\"hello\"}", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ToolContext is required");
    }

    private ToolDescriptor descriptor(List<String> tags) {
        return new ToolDescriptor(
                "math.add",
                "Adds two values",
                schema(),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("java.lang.String"),
                        null,
                        null,
                        null
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                tags,
                "1.0"
        );
    }

    private ObjectNode schema() {
        ObjectNode schema = JacksonUtils.getDefaultObjectMapper().createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("value").put("type", "string");
        return schema;
    }

    @SuppressWarnings("unchecked")
    private void primeInvoker(
            DubboGenericInvoker invoker,
            ToolDescriptor.InvokeInfo invokeInfo,
            ReferenceConfig<GenericService> reference
    ) throws Exception {
        Field field = DubboGenericInvoker.class.getDeclaredField("referenceCache");
        field.setAccessible(true);
        ConcurrentMap<String, ReferenceConfig<GenericService>> cache =
                (ConcurrentMap<String, ReferenceConfig<GenericService>>) field.get(invoker);
        cache.put(DubboReferenceFactory.keyFor(invokeInfo), reference);
    }
}
