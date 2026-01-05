# Remote Tools Stub Starter

Spring Boot auto-configuration for the consumer side (gateway/agent) that wires discovery, catalog subscriptions, and
tool callbacks.

## Auto-configured beans

- `ConfigService`, `NamingService` (Nacos)
- `RemoteToolCatalog`
- `DubboGenericInvoker`
- `ToolArgsMapper`
- `RemoteToolCallbackProvider` (Spring AI)
- `NacosProviderDiscoveryService` and `NacosToolCatalogSubscriberService`

## Example properties (aligned with examples)

```yaml
remote-tools:
  stub:
    enabled: true
    discovery-service-name: remote-tools-provider
    nacos:
      group: tools
```

Optional overrides (all have defaults):

```yaml
remote-tools:
  stub:
    default-timeout-ms: 5000
    config-timeout-ms: 3000
    max-tool-input-size-bytes: 65536
    schema-cache-max-size: 256
    nacos:
      server-addr: 127.0.0.1:8848
```

## When to use

Add this starter to any LLM gateway/agent that should discover and call remote tools without compile-time stubs.
