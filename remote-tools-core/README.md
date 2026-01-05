# Remote Tools Core

Shared contracts and utilities used by both providers and consumers. This module stays framework-light so other modules
can reuse the same tool model without pulling in Spring or Dubbo.

## What it includes

- `ToolDescriptor` and `ToolCatalogDocument` as the canonical semantic model.
- `ToolCatalogCodec` for deterministic JSON encoding/decoding.
- `RemoteToolsErrorEnvelope` and helpers to return consistent error payloads.
- `JacksonUtils`, `ErrorEnvelopeUtils`, and `Digests` for common JSON and hashing tasks.
- `SpringAiUtils` and `ToolNameUtils` for Spring AI integration and display naming.

## How it fits

- Providers use it to build and publish catalogs.
- Consumers use it to parse catalogs and validate inputs.

## Tests

- `ToolCatalogCodecTest` validates encode/decode roundtrip and digest behavior.

## Tool name prefixing

When you need display names that distinguish providers, use `ToolNameUtils.prefixedToolName(providerApp, toolName)` to
produce `<providerApp>::<toolName>` and `ToolNameUtils.originalToolName(prefixed)` to recover the canonical name.
