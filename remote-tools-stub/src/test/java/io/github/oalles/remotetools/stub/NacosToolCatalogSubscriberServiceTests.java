package io.github.oalles.remotetools.stub;

import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NacosToolCatalogSubscriberServiceTests {

    @Test
    void subscribeThenUnsubscribeIgnoresLateListenerEvent() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        ToolCatalogCodec codec = mock(ToolCatalogCodec.class);
        RemoteToolCatalog catalog = new RemoteToolCatalog();
        RemoteToolCallbackProvider callbackProvider = mock(RemoteToolCallbackProvider.class);
        DubboGenericInvoker invoker = mock(DubboGenericInvoker.class);
        ExecutorService executor = new DirectExecutorService();

        NacosToolCatalogSubscriberService service = new NacosToolCatalogSubscriberService(
                configService,
                codec,
                catalog,
                callbackProvider,
                invoker,
                5000L,
                executor
        );

        ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
        doNothing().when(configService).addListener(eq("dataId"), eq("group"), listenerCaptor.capture());
        when(configService.getConfig("dataId", "group", 5000L)).thenReturn(null);

        service.subscribe("providerA", "dataId", "group");
        service.unsubscribe("providerA");

        Listener listener = listenerCaptor.getValue();
        assertThat(listener).isNotNull();
        listener.receiveConfigInfo("{\"protocolVersion\":\"1\",\"provider\":{},\"tools\":[]}");

        assertThat(catalog.listAll()).isEmpty();
        verify(codec, never()).read(anyString());
        verify(callbackProvider, atLeastOnce()).refreshFromCatalog(catalog);
    }

    @Test
    void unsubscribeRefreshesCallbacksAndClearsDubboCache() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        ToolCatalogCodec codec = mock(ToolCatalogCodec.class);
        RemoteToolCatalog catalog = new RemoteToolCatalog();
        RemoteToolCallbackProvider callbackProvider = mock(RemoteToolCallbackProvider.class);
        DubboGenericInvoker invoker = mock(DubboGenericInvoker.class);
        ExecutorService executor = new DirectExecutorService();

        NacosToolCatalogSubscriberService service = new NacosToolCatalogSubscriberService(
                configService,
                codec,
                catalog,
                callbackProvider,
                invoker,
                5000L,
                executor
        );

        ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
        doNothing().when(configService).addListener(eq("catalogDataId"), eq("group"), listenerCaptor.capture());
        when(configService.getConfig("catalogDataId", "group", 5000L)).thenReturn("{\"dummy\":true}");

        ToolCatalogDocument doc = sampleDocument(
                "providerA",
                List.of(),
                null,
                null
        );
        when(codec.read(anyString())).thenReturn(doc);

        String dubboDataId = "com.example.MathService:::provider:providerA";
        when(configService.getConfig(eq(dubboDataId), eq("dubbo"), eq(5000L))).thenReturn(
                "{\"methods\":[{\"name\":\"add\",\"parameterTypes\":[\"com.example.AddRequest\"]}],"
                        + "\"parameters\":{\"group\":\"g1\",\"version\":\"v1\"}}"
        );

        service.subscribe("providerA", "catalogDataId", "group");

        Map<String, ?> dubboCache = readDubboCache(service);
        assertThat(dubboCache).containsKey(dubboDataId);
        assertThat(catalog.listAll()).isNotEmpty();
        ToolDescriptor descriptor = catalog.findByName("math.add").orElseThrow();
        assertThat(descriptor.invoke().paramTypes()).containsExactly("com.example.AddRequest");

        reset(callbackProvider);

        service.unsubscribe("providerA");

        assertThat(readDubboCache(service)).doesNotContainKey(dubboDataId);
        assertThat(catalog.listAll()).isEmpty();
        verify(callbackProvider).refreshFromCatalog(catalog);
        verify(invoker, times(2)).removeReferencesForProvider("providerA");
    }

    @Test
    void subscribeSkipsDubboMetadataWhenInvocationIsComplete() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        ToolCatalogCodec codec = mock(ToolCatalogCodec.class);
        RemoteToolCatalog catalog = new RemoteToolCatalog();
        RemoteToolCallbackProvider callbackProvider = mock(RemoteToolCallbackProvider.class);
        DubboGenericInvoker invoker = mock(DubboGenericInvoker.class);
        ExecutorService executor = new DirectExecutorService();

        NacosToolCatalogSubscriberService service = new NacosToolCatalogSubscriberService(
                configService,
                codec,
                catalog,
                callbackProvider,
                invoker,
                5000L,
                executor
        );

        ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
        doNothing().when(configService).addListener(eq("catalogDataId"), eq("group"), listenerCaptor.capture());
        when(configService.getConfig("catalogDataId", "group", 5000L)).thenReturn("{\"dummy\":true}");

        ToolCatalogDocument doc = sampleDocument(
                "providerA",
                List.of("com.example.AddRequest"),
                "g1",
                "v1"
        );
        when(codec.read(anyString())).thenReturn(doc);

        service.subscribe("providerA", "catalogDataId", "group");

        String dubboDataId = "com.example.MathService:::provider:providerA";
        verify(configService, never()).getConfig(eq(dubboDataId), eq("dubbo"), eq(5000L));
        assertThat(readDubboCache(service)).doesNotContainKey(dubboDataId);
    }

    @Test
    void receiveConfigInfoRunsAsync() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        ToolCatalogCodec codec = mock(ToolCatalogCodec.class);
        RemoteToolCatalog catalog = new RemoteToolCatalog();
        RemoteToolCallbackProvider callbackProvider = mock(RemoteToolCallbackProvider.class);
        DubboGenericInvoker invoker = mock(DubboGenericInvoker.class);
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            NacosToolCatalogSubscriberService service = new NacosToolCatalogSubscriberService(
                    configService,
                    codec,
                    catalog,
                    callbackProvider,
                    invoker,
                    5000L,
                    executor
            );

            ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
            doNothing().when(configService).addListener(eq("catalogDataId"), eq("group"), listenerCaptor.capture());
            when(configService.getConfig("catalogDataId", "group", 5000L)).thenReturn(null);

            ToolCatalogDocument doc = sampleDocument(
                    "providerA",
                    List.of(),
                    null,
                    null
            );

            CountDownLatch parseStarted = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            CountDownLatch refreshed = new CountDownLatch(1);
            when(codec.read(anyString())).thenAnswer(invocation -> {
                parseStarted.countDown();
                release.await(5, TimeUnit.SECONDS);
                return doc;
            });
            doAnswer(invocation -> {
                refreshed.countDown();
                return null;
            }).when(callbackProvider).refreshFromCatalog(catalog);

            service.subscribe("providerA", "catalogDataId", "group");
            Listener listener = listenerCaptor.getValue();

            assertTimeoutPreemptively(Duration.ofMillis(200), () ->
                    listener.receiveConfigInfo("{\"protocolVersion\":\"1\",\"provider\":{},\"tools\":[]}")
            );

            assertThat(parseStarted.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(catalog.listAll()).isEmpty();

            release.countDown();
            assertThat(refreshed.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(catalog.listAll()).isNotEmpty();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void receiveConfigInfoCleansReferencesBeforeRefresh() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        ToolCatalogCodec codec = mock(ToolCatalogCodec.class);
        RemoteToolCatalog catalog = new RemoteToolCatalog();
        RemoteToolCallbackProvider callbackProvider = mock(RemoteToolCallbackProvider.class);
        DubboGenericInvoker invoker = mock(DubboGenericInvoker.class);
        ExecutorService executor = new DirectExecutorService();

        NacosToolCatalogSubscriberService service = new NacosToolCatalogSubscriberService(
                configService,
                codec,
                catalog,
                callbackProvider,
                invoker,
                5000L,
                executor
        );

        ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
        doNothing().when(configService).addListener(eq("catalogDataId"), eq("group"), listenerCaptor.capture());
        when(configService.getConfig("catalogDataId", "group", 5000L)).thenReturn(null);
        when(codec.read(anyString())).thenReturn(sampleDocument(
                "providerA",
                List.of(),
                null,
                null
        ));

        service.subscribe("providerA", "catalogDataId", "group");

        Listener listener = listenerCaptor.getValue();
        listener.receiveConfigInfo("{\"protocolVersion\":\"1\",\"provider\":{},\"tools\":[]}");

        var order = inOrder(invoker, callbackProvider);
        order.verify(invoker).removeReferencesForProvider("providerA");
        order.verify(callbackProvider).refreshFromCatalog(catalog);
    }

    private ToolCatalogDocument sampleDocument(
            String providerApp,
            List<String> paramTypes,
            String group,
            String version
    ) {
        ToolDescriptor descriptor = new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                JacksonUtils.getDefaultObjectMapper().createObjectNode().put("type", "object"),
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        paramTypes,
                        group,
                        version,
                        null
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                List.of("math"),
                "1.0"
        );

        return new ToolCatalogDocument(
                "1",
                new ToolCatalogDocument.ProviderInfo(providerApp, "local", "default"),
                List.of(descriptor),
                "digest",
                Instant.parse("2024-01-01T00:00:00Z")
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, ?> readDubboCache(NacosToolCatalogSubscriberService service) throws Exception {
        Field field = NacosToolCatalogSubscriberService.class.getDeclaredField("dubboCache");
        field.setAccessible(true);
        return (Map<String, ?>) field.get(service);
    }

    private static final class DirectExecutorService extends AbstractExecutorService {
        private volatile boolean shutdown;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return List.of();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }

        @Override
        public void execute(Runnable command) {
            command.run();
        }
    }
}
