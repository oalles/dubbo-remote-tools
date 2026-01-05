package io.github.oalles.remotetools.core;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SpringAiUtilsTests {

    @Test
    void buildCallbackIndexMatchesSpringAiProvider() {
        ExampleTool tool = new ExampleTool();

        Map<String, ToolCallback> expected = buildProviderIndex(tool);
        Map<String, ToolCallback> actual = SpringAiUtils.buildCallbackIndex(tool);

        assertThat(actual.keySet()).containsExactlyInAnyOrderElementsOf(expected.keySet());
        assertThat(actual).hasSize(expected.size());
    }

    private Map<String, ToolCallback> buildProviderIndex(Object toolObject) {
        MethodToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(toolObject)
                .build();
        Map<String, ToolCallback> index = new HashMap<>();
        for (ToolCallback callback : provider.getToolCallbacks()) {
            index.put(callback.getToolDefinition().name(), callback);
        }
        return index;
    }

    static final class ExampleTool {
        @Tool(name = "greet.user", description = "Greets the user")
        public String greet(String name) {
            return "Hello " + name;
        }
    }
}
