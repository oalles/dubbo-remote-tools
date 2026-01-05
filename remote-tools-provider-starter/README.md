# Remote Tools Provider Starter

Spring Boot auto-configuration that wires the provider runtime into a Dubbo application and publishes tool catalogs
automatically.

## What it auto-configures

- `ToolCatalogGenerator`
- `ToolCatalogPublisher` (Nacos Config)
- `ToolProviderRegistrar` (Nacos Naming)
- `DubboExportedServiceListener`
- Optional endpoint `GET /tools/catalog` if web is present

Activation: `remote-tools.provider.enabled=true`.

## Key properties (aligned with examples)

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

## Typical workflow

1. Add `remote-tools-provider-starter` to the provider app.
2. Export Dubbo services and annotate methods with `@Tool`.
3. Start the app; the starter handles catalog generation and publishing.
