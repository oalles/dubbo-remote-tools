package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.dubbo.DubboReferenceFactory;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.dubbo.rpc.service.GenericService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DubboGenericInvokerRpcContextAttachmentsTests {

    @AfterEach
    void clearRpcContext() {
        RpcContext.removeClientAttachment();
    }

    @Test
    void invokeRestoresRpcContextAttachmentsOnSuccess() throws Exception {
        ToolDescriptor descriptor = descriptor();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);
        when(service.$invoke(anyString(), any(String[].class), any(Object[].class))).thenReturn("OK");

        primeInvoker(invoker, descriptor.invoke(), reference);

        RpcContext.getContext().setAttachments(Map.of("origKey", "origValue"));

        Object result = invoker.invoke(descriptor, new Object[]{}, Map.of("tempKey", "tempValue"));
        assertThat(result).isEqualTo("OK");

        Map<String, String> after = RpcContext.getContext().getAttachments();
        assertThat(after).containsEntry("origKey", "origValue");
        assertThat(after).doesNotContainKey("tempKey");
    }

    @Test
    void invokeRestoresRpcContextAttachmentsOnException() throws Exception {
        ToolDescriptor descriptor = descriptor();
        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);

        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);
        GenericService service = mock(GenericService.class);
        when(reference.get()).thenReturn(service);
        when(service.$invoke(anyString(), any(String[].class), any(Object[].class)))
                .thenThrow(new RuntimeException("upstream fail"));

        primeInvoker(invoker, descriptor.invoke(), reference);

        RpcContext.getContext().setAttachments(Map.of("origKey", "origValue"));

        assertThatThrownBy(() -> invoker.invoke(descriptor, new Object[]{}, Map.of("tempKey", "tempValue")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("upstream fail");

        Map<String, String> after = RpcContext.getContext().getAttachments();
        assertThat(after).containsEntry("origKey", "origValue");
        assertThat(after).doesNotContainKey("tempKey");
    }

    private ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                JacksonUtils.createObjectNode(),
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
                null,
                null
        );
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
