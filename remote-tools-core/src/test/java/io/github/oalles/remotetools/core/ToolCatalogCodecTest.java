package io.github.oalles.remotetools.core;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.oalles.remotetools.core.util.JacksonUtils;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToolCatalogCodecTest {

    private final JacksonToolCatalogCodec codec = new JacksonToolCatalogCodec();

    @Test
    void roundTripEncodeDecode() {
        ToolCatalogDocument original = sampleDocument();

        String json = codec.write(original);
        ToolCatalogDocument decoded = codec.read(json);

        assertThat(decoded.protocolVersion()).isEqualTo(original.protocolVersion());
        assertThat(decoded.provider().appName()).isEqualTo(original.provider().appName());
        assertThat(decoded.tools()).hasSize(1);
        assertThat(decoded.tools().getFirst().toolName()).isEqualTo("math.add");
        assertThat(decoded.digest()).isEqualTo(original.digest());
        assertThat(decoded.generatedAt()).isEqualTo(original.generatedAt());
    }

    @Test
    void digestIsNotEmpty() {
        ToolCatalogDocument doc = sampleDocument();
        assertThat(doc.digest()).isNotBlank();
    }

    @Test
    void invalidJsonThrowsException() {
        assertThatThrownBy(() -> codec.read("{not-json}"))
                .isInstanceOf(ToolCatalogException.class);
    }

    private ToolCatalogDocument sampleDocument() {
        JsonNode inputSchema = JacksonUtils.getDefaultObjectMapper()
                .createObjectNode()
                .put("type", "object");
        ToolDescriptor tool = new ToolDescriptor(
                "math.add",
                "Adds two numbers",
                inputSchema,
                null,
                new ToolDescriptor.InvokeInfo(
                        "com.example.MathService",
                        "add",
                        List.of("com.example.AddRequest"),
                        null,
                        null,
                        3000
                ),
                ToolDescriptor.Policy.exposedByDefault(),
                List.of("math"),
                "1.0"
        );

        ToolCatalogDocument doc = new ToolCatalogDocument(
                "1",
                new ToolCatalogDocument.ProviderInfo("tools-provider-math", "local", "default"),
                List.of(tool),
                "",
                Instant.parse("2024-01-01T00:00:00Z")
        );

        String digest = Digests.sha256Hex(codec.write(doc));
        return new ToolCatalogDocument(
                doc.protocolVersion(),
                doc.provider(),
                doc.tools(),
                digest,
                doc.generatedAt()
        );
    }
}
