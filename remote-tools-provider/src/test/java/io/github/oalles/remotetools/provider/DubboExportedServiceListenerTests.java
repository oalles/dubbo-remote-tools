package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.JacksonToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogCodec;
import io.github.oalles.remotetools.core.ToolCatalogDocument;
import io.github.oalles.remotetools.core.ToolDescriptor;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.apache.dubbo.config.ApplicationConfig;
import org.apache.dubbo.config.spring.ServiceBean;
import org.apache.dubbo.config.spring.context.event.ServiceBeanExportedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;
import org.springframework.core.env.Environment;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DubboExportedServiceListenerTests {

    @Test
    void allowlistMatchesToolNamePublishesCatalog() {
        ToolCatalogGenerator generator = mock(ToolCatalogGenerator.class);
        ToolCatalogPublisher publisher = mock(ToolCatalogPublisher.class);
        ToolProviderRegistrar registrar = mock(ToolProviderRegistrar.class);
        ToolCatalogCodec codec = new JacksonToolCatalogCodec();
        Environment environment = mock(Environment.class);
        ToolCatalogState state = new ToolCatalogState();

        ToolDescriptor descriptor = new ToolDescriptor(
                "orders.create",
                "Creates an order",
                JacksonUtils.createObjectNode(),
                null,
                null,
                new ToolDescriptor.Policy(false),
                null,
                null
        );
        when(generator.generateForExportedService(any())).thenReturn(List.of(descriptor));

        DubboExportedServiceListener listener = new DubboExportedServiceListener(
                generator,
                publisher,
                registrar,
                codec,
                environment,
                state,
                "tools-catalog::{appName}",
                "TOOLS",
                "remote-tools-provider",
                "1",
                null,
                null,
                List.of("orders.*"),
                List.of()
        );

        ServiceBeanExportedEvent event = mock(ServiceBeanExportedEvent.class);
        ServiceBean<?> serviceBean = serviceBean("orders-app");
        when(event.getServiceBean()).thenReturn(serviceBean);

        listener.onApplicationEvent(event);

        ArgumentCaptor<ToolCatalogDocument> docCaptor = ArgumentCaptor.forClass(ToolCatalogDocument.class);
        verify(publisher).publish(eq("tools-catalog::orders-app"), eq("TOOLS"), docCaptor.capture());
        verify(registrar).register(eq("remote-tools-provider"), eq("TOOLS"), eq("tools-catalog::orders-app"), any());

        ToolCatalogDocument published = docCaptor.getValue();
        assertThat(published.tools()).hasSize(1);
        assertThat(published.tools().getFirst().toolName()).isEqualTo("orders.create");
    }

    @Test
    void noAllowlistAndNotExposedSkipsPublish() {
        ToolCatalogGenerator generator = mock(ToolCatalogGenerator.class);
        ToolCatalogPublisher publisher = mock(ToolCatalogPublisher.class);
        ToolProviderRegistrar registrar = mock(ToolProviderRegistrar.class);
        ToolCatalogCodec codec = new JacksonToolCatalogCodec();
        Environment environment = mock(Environment.class);
        ToolCatalogState state = new ToolCatalogState();

        ToolDescriptor descriptor = new ToolDescriptor(
                "orders.create",
                "Creates an order",
                JacksonUtils.createObjectNode(),
                null,
                null,
                new ToolDescriptor.Policy(false),
                null,
                null
        );
        when(generator.generateForExportedService(any())).thenReturn(List.of(descriptor));

        DubboExportedServiceListener listener = new DubboExportedServiceListener(
                generator,
                publisher,
                registrar,
                codec,
                environment,
                state,
                "tools-catalog::{appName}",
                "TOOLS",
                "remote-tools-provider",
                "1",
                null,
                null,
                List.of(),
                List.of()
        );

        ServiceBeanExportedEvent event = mock(ServiceBeanExportedEvent.class);
        ServiceBean<?> serviceBean = serviceBean("orders-app");
        when(event.getServiceBean()).thenReturn(serviceBean);

        listener.onApplicationEvent(event);

        verify(publisher, never()).publish(any(), any(), any());
        verify(registrar, never()).register(any(), any(), any(), any());
        assertThat(state.latest()).isEmpty();
    }

    @Test
    void noAllowedToolsUnpublishesPreviousCatalog() throws Exception {
        ToolCatalogGenerator generator = mock(ToolCatalogGenerator.class);
        ToolCatalogPublisher publisher = mock(ToolCatalogPublisher.class);
        ToolProviderRegistrar registrar = mock(ToolProviderRegistrar.class);
        ToolCatalogCodec codec = new JacksonToolCatalogCodec();
        Environment environment = mock(Environment.class);
        ToolCatalogState state = new ToolCatalogState();

        ToolDescriptor descriptor = new ToolDescriptor(
                "orders.create",
                "Creates an order",
                JacksonUtils.createObjectNode(),
                null,
                null,
                new ToolDescriptor.Policy(false),
                null,
                null
        );
        when(generator.generateForExportedService(any())).thenReturn(List.of(descriptor));

        DubboExportedServiceListener listener = new DubboExportedServiceListener(
                generator,
                publisher,
                registrar,
                codec,
                environment,
                state,
                "tools-catalog::{appName}",
                "TOOLS",
                "remote-tools-provider",
                "1",
                null,
                null,
                List.of(),
                List.of()
        );

        ToolCatalogDocument document = new ToolCatalogDocument(
                "1",
                new ToolCatalogDocument.ProviderInfo("orders-app", "local", "default"),
                List.of(),
                "digest",
                java.time.Instant.parse("2024-01-01T00:00:00Z")
        );
        state.update(document);
        readToolsByApp(listener).put("orders-app", new ConcurrentHashMap<>());
        readDigestByApp(listener).put("orders-app", "digest");

        ServiceBeanExportedEvent event = mock(ServiceBeanExportedEvent.class);
        ServiceBean<?> serviceBean = serviceBean("orders-app");
        when(event.getServiceBean()).thenReturn(serviceBean);

        listener.onApplicationEvent(event);

        verify(publisher).delete("tools-catalog::orders-app", "TOOLS");
        verify(registrar).unregister("remote-tools-provider", "TOOLS", "tools-catalog::orders-app");
        verify(publisher, never()).publish(any(), any(), any());
        verify(registrar, never()).register(any(), any(), any(), any());
        assertThat(state.latest()).isEmpty();
        assertThat(readToolsByApp(listener)).doesNotContainKey("orders-app");
        assertThat(readDigestByApp(listener)).doesNotContainKey("orders-app");
    }

    private ServiceBean<?> serviceBean(String appName) {
        @SuppressWarnings("unchecked")
        ServiceBean<?> serviceBean = mock(ServiceBean.class);
        ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getName()).thenReturn(appName);
        when(serviceBean.getApplication()).thenReturn(applicationConfig);
        when(serviceBean.getInterfaceClass()).thenReturn((Class) SampleService.class);
        OngoingStubbing<?> ongoingStubbing = when(serviceBean.getRef()).thenReturn(new Object());
        return serviceBean;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, ToolDescriptor>> readToolsByApp(DubboExportedServiceListener listener)
            throws Exception {
        Field field = DubboExportedServiceListener.class.getDeclaredField("toolsByApp");
        field.setAccessible(true);
        return (Map<String, Map<String, ToolDescriptor>>) field.get(listener);
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> readDigestByApp(DubboExportedServiceListener listener) throws Exception {
        Field field = DubboExportedServiceListener.class.getDeclaredField("digestByApp");
        field.setAccessible(true);
        return (Map<String, String>) field.get(listener);
    }

    interface SampleService {
        String create(String input);
    }
}
