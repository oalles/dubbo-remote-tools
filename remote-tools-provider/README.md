# Remote Tools Provider Runtime

Runs inside Dubbo provider apps. It scans `@Tool`-annotated methods, builds a semantic catalog, and publishes that
catalog to Nacos so consumers can discover tools without stubs.

## What it does

- Listens to Dubbo export events and inspects exported services.
- Extends providers with `@Tool` so Spring AI (`MethodToolCallback`) can extract tool semantics.
- Publishes `ToolCatalogDocument` to **Nacos Config**.
- Registers provider instances in **Nacos Naming** with catalog pointers (`tools.catalogRef`, `tools.digest`,
  `tools.protocolVersion`, `remoteTools.app`).

## Important behaviors

- **Idempotent publishing**: compute digests to avoid unnecessary writes.
- **Interface validation**: ensure `@Tool` methods exist on the Dubbo interface.
- **Safe exposure defaults**: tools are hidden unless allowlisted or explicitly exposed.
- **Unpublish on empty allowlist**: removes catalogs and unregisters instances when nothing is allowed.

## Files of interest

- `SpringAiToolCatalogGenerator` - builds descriptors and invocation hints.
- `DubboExportedServiceListener` - orchestrates generation and publishing.
- `NacosToolProviderRegistrar` - registers instance metadata in Nacos Naming.

## Configuration (aligned with examples)

```yaml
remote-tools:
  provider:
    enabled: true
    discovery-service-name: remote-tools-provider
    data-id-pattern: tools-catalog::{appName}
    protocol-version: "1"
    allow:
      - "math-*"
    nacos:
      group: tools
```

The example providers omit `remote-tools.provider.nacos.server-addr` because it defaults to `127.0.0.1:8848`.
Override it only when you are not using the local Nacos compose.

## How it fits

- Used directly by provider apps or via the provider starter.
- Paired with the stub runtime on the consumer side.
