package io.github.oalles.remotetools.stub;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.dubbo.DubboReferenceFactory;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.dubbo.rpc.service.GenericService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DubboGenericInvokerAttachmentsTests {

    @Test
    void attachmentsAreSerializedToJsonStrings() throws Exception {
        ToolDescriptor descriptor = descriptor();
        ToolArgsMapper argsMapper = new ToolArgsMapper();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);

        String expected = JacksonUtils.toJson(Map.of("trace", "123"));
        when(service.$invoke(eq("add"), any(String[].class), any(Object[].class))).thenAnswer(invocation -> {
            assertThat(RpcContext.getClientAttachment().getAttachment("meta")).isEqualTo(expected);
            return Map.of("status", "ok");
        });

        primeInvoker(invoker, descriptor.invoke(), reference);

        RemoteDubboToolCallback callback = RemoteDubboToolCallback.builder()
                .descriptor(descriptor)
                .argsMapper(argsMapper)
                .invoker(invoker)
                .build();

        ToolContext toolContext = new ToolContext(Map.of("meta", Map.of("trace", "123")));
        callback.call("{\"value\":\"hello\"}", toolContext);

        RpcContext.removeClientAttachment();
    }

    private ToolDescriptor descriptor() {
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
                null,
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
