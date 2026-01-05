# Remote Tools Stub Runtime

Consumer-side runtime that discovers provider catalogs, keeps them hot-reloaded, and exposes remote tools to Spring AI
as dynamic `ToolCallback`s via `RemoteToolCallbackProvider`.

## What it does

- Subscribes to Nacos Naming for providers that publish `tools.catalogRef`.
- Loads and watches catalogs from Nacos Config (hot reload).
- Builds `RemoteToolCatalog` and exposes a dynamic `ToolCallbackProvider` so Spring AI sees the remote tools.
- Invokes remote tools via Dubbo `GenericService`.

## Components and responsibilities

- **Nacos discovery**: watches provider instances and their metadata.
- **Catalog subscriber**: loads JSON catalogs and enriches missing invocation hints from Dubbo metadata
  (Nacos Config group `dubbo`) when needed.
- **RemoteToolCatalog**: keeps provider-scoped tool descriptors in memory.
- **DubboGenericInvoker**: caches `GenericService` references and performs `$invoke(...)`.
- **ToolArgsMapper**: converts JSON input to `Object[]` arguments using schema order.
- **RemoteDubboToolCallback**: validates, maps, invokes, and returns JSON or an error envelope.

## Runtime behavior and safety

- Enforces `maxToolInputSizeBytes` and validates input against JSON Schema.
- Only tools with `policy.exposeToLlm == true` are exposed to the LLM runtime.
- Caches schemas and Dubbo references to reduce latency.
- Maps `ToolContext` to RPC attachments and restores `RpcContext` per call.

## Configuration (aligned with examples)

```yaml
remote-tools:
  stub:
    enabled: true
    discovery-service-name: remote-tools-provider
    nacos:
      group: tools
```

Optional overrides (all have defaults, see `remote-tools-stub-starter`):

```yaml
remote-tools:
  stub:
    default-timeout-ms: 5000
    config-timeout-ms: 3000
    max-tool-input-size-bytes: 65536
    schema-cache-max-size: 256
    catalog:
      subscriber:
        executor-threads: 2
    nacos:
      server-addr: 127.0.0.1:8848
```
