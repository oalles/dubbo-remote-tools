package io.github.oalles.remotetools.stub;

import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import io.github.oalles.remotetools.stub.dubbo.DubboReferenceFactory;
import org.apache.dubbo.config.ReferenceConfig;
import org.apache.dubbo.rpc.service.GenericService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.ConcurrentMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DubboGenericInvokerTests {

    @Test
    void removeReferencesForProviderDestroysAndClearsCache() throws Exception {
        ToolDescriptor descriptor = new ToolDescriptor(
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

        DubboGenericInvoker invoker = new DubboGenericInvoker(5000);
        ReferenceConfig<GenericService> reference = mock(ReferenceConfig.class);

        String key = DubboReferenceFactory.keyFor(descriptor.invoke());
        ConcurrentMap<String, ReferenceConfig<GenericService>> cache = readReferenceCache(invoker);
        cache.put(key, reference);

        invoker.registerDescriptorProvider(descriptor, "providerA");
        invoker.removeReferencesForProvider("providerA");

        verify(reference).destroy();
        assertThat(cache).doesNotContainKey(key);
    }

    @SuppressWarnings("unchecked")
    private ConcurrentMap<String, ReferenceConfig<GenericService>> readReferenceCache(DubboGenericInvoker invoker)
            throws Exception {
        Field field = DubboGenericInvoker.class.getDeclaredField("referenceCache");
        field.setAccessible(true);
        return (ConcurrentMap<String, ReferenceConfig<GenericService>>) field.get(invoker);
    }
}
