package io.github.oalles.remotetools.provider;

import io.github.oalles.remotetools.core.ToolDescriptor;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpringAiToolCatalogGeneratorTests {

    @Test
    void generateForExportedServicePublishesParamTypesAndGroupVersion() {
        SpringAiToolCatalogGenerator generator = new SpringAiToolCatalogGenerator();
        ExportedServiceInfo serviceInfo = new ExportedServiceInfo(
                "math-app",
                MathService.class,
                new MathServiceImpl(),
                "math-group",
                "1.0.0"
        );

        List<ToolDescriptor> descriptors = generator.generateForExportedService(serviceInfo);

        assertThat(descriptors).hasSize(1);
        ToolDescriptor descriptor = descriptors.get(0);
        assertThat(descriptor.toolName()).isEqualTo("math.add");
        assertThat(descriptor.invoke()).isNotNull();
        assertThat(descriptor.invoke().paramTypes()).containsExactly(AddRequest.class.getName());
        assertThat(descriptor.invoke().group()).isEqualTo("math-group");
        assertThat(descriptor.invoke().version()).isEqualTo("1.0.0");
    }

    @Test
    void toolContextMethodsAreIncludedAndTagged() {
        SpringAiToolCatalogGenerator generator = new SpringAiToolCatalogGenerator();
        ExportedServiceInfo serviceInfo = new ExportedServiceInfo(
                "ctx-app",
                ContextService.class,
                new ContextServiceImpl(),
                null,
                null
        );

        List<ToolDescriptor> descriptors = generator.generateForExportedService(serviceInfo);

        assertThat(descriptors).hasSize(1);
        ToolDescriptor descriptor = descriptors.get(0);
        assertThat(descriptor.tags()).contains("requires-tool-context");
    }

    interface MathService {
        int add(AddRequest request);
    }

    interface ContextService {
        String greet(AddRequest request, ToolContext toolContext);
    }

    static final class MathServiceImpl implements MathService {
        @Override
        @Tool(name = "math.add", description = "Adds numbers")
        public int add(AddRequest request) {
            return request.left + request.right;
        }
    }

    static final class ContextServiceImpl implements ContextService {
        @Override
        @Tool(name = "ctx.greet", description = "Greets with context")
        public String greet(AddRequest request, ToolContext toolContext) {
            return "Hello " + request.left;
        }
    }

    record AddRequest(int left, int right) {
    }
}
