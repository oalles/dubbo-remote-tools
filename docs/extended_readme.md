# Dubbo Remote Tools

PoC that makes **Dubbo RPC services include Spring AI tools**.

Providers publish a semantic catalog (name, description, JSON schema, invocation hints) to **Nacos Config**.

A gateway (or any stub-side app) subscribes and turns that catalog into a dynamic `ToolCallbackProvider`. The LLM sees
tools with full semantics; Dubbo still does all the invocation work.

**Dubbo is the execution layer; this project add the semantic layer**.

## Mental model: semantics vs invocation

Spring AI already splits these concerns in `MethodToolCallback`:

```java
// Semantics (what the LLM sees)
private final ToolDefinition toolDefinition;
private final ToolMetadata toolMetadata;

// Invocation (how the tool executes locally)
private final Method toolMethod;
@Nullable
private final Object toolObject;
```

We keep the same idea but swap out the invocation path:

- **Provider side**: `@Tool` extends Dubbo services so `MethodToolCallback` can extract semantics.
- **Execution**: the stub maps JSON to args and calls `GenericService.$invoke(...)` (pure Dubbo).
- **Stub side**: `RemoteToolCallbackProvider` turns the catalog into dynamic `ToolCallback`s for Spring AI.

**Mapping in this PoC**

- `ToolDescriptor.toolName` -> `ToolDefinition.name`
- `ToolDescriptor.description` -> `ToolDefinition.description`
- `ToolDescriptor.inputSchema` -> `ToolDefinition.inputSchema`
- `ToolMetadata` is empty by default (customizable via the callback builder)

> Goal: keep the semantic surface stable and swap only the invocation path.

## Architecture overview

```
Provider (Dubbo service + @Tool)
    |
    | (1) generate ToolCatalogDocument (JSON)
    | (2) publish to Nacos Config: tools-catalog::{appName}
    | (3) register metadata in Nacos Naming -> tools.catalogRef
    V
Nacos Config  <->  Nacos Naming (pointers/instances)
    ^
    | consumer/subscriber (gateway or stub near the LLM)
    |  - subscribe Naming -> read tools.catalogRef -> getConfig/addListener
    |  - keep RemoteToolCatalog in memory
    |  - build ToolCallback[] dynamically
    V
Spring AI (dynamic ToolCallbackProvider)  ->  LLM calls ToolCallback
    |
    `-> RemoteDubboToolCallback -> ToolArgsMapper -> DubboGenericInvoker -> GenericService.$invoke(...)
```

## Provider-side flow

1. Dubbo exports a service.
2. `DubboExportedServiceListener` detects the export event.
3. `SpringAiToolCatalogGenerator` scans `@Tool` methods and reuses Spring AI to create semantic definitions.
4. The generator produces `ToolDescriptor` records (semantics + invocation hints).
5. `NacosToolCatalogPublisher` publishes the catalog JSON to Nacos Config.
6. `NacosToolProviderRegistrar` registers the provider instance in Nacos Naming with metadata:
    - `tools.catalogRef`
    - `tools.digest`
    - `tools.protocolVersion`
    - `remoteTools.app`
7. If no tools are allowed by policy, the catalog is removed and the instance is unregistered.

## Consumer-side flow (gateway / stub)

1. `NacosProviderDiscoveryService` watches Nacos Naming for provider instances.
2. For each provider, it reads `tools.catalogRef` and subscribes to that config in Nacos.
3. `NacosToolCatalogSubscriberService` parses catalogs and enriches missing invocation info from Dubbo metadata when
   needed.
4. `RemoteToolCatalog` stores provider-scoped tool descriptors in memory.
5. `RemoteToolCallbackProvider` builds a dynamic list of `ToolCallback`s and exposes them to Spring AI.

Only tools with `policy.exposeToLlm == true` are exposed to the LLM runtime.

## Dubbo execution model (why this fits)

**Dubbo already provides discovery, routing, load balancing, retries, and timeouts**. `GenericService` enables stubless
invocation using:

- interface name
- method name
- parameter type names

### Binary payload and the invocation triple

On the stub side the RPC payload is **binary Dubbo**, not JSON. The only JSON involved is the tool input used to build
arguments. The invocation itself is identified by the **triple** `(interface, method, parameter types)` plus a binary
argument payload (and optional attachments) sent over the Dubbo protocol. Implications:

- The catalog schema must stay aligned with the provider method signature.
- Wire data is opaque to the LLM; debugging relies on Dubbo logs/tooling.
- Signature changes require a new catalog publish to keep the triple consistent.

**That makes it **ideal for LLM-driven calls where inputs are JSON and the consumer does not compile against provider
interfaces**.

**Quick start reference:** the official Dubbo Java SDK starter guide is a good refresher on bootstrapping Dubbo apps and
registries: [Dubbo Java SDK starter quick start](https://cn.dubbo.apache.org/en/overview/mannual/java-sdk/quick-start/starter/).

## Nacos roles (Config vs Naming)

Nacos is used in two roles:

- **Nacos Config**
    - Stores the full semantic catalog (`ToolCatalogDocument`) per provider, e.g. `tools-catalog::{appName}`.
    - Supports listeners for hot reload.
- **Nacos Naming**
    - Stores live instances plus small metadata.
    - We write `tools.catalogRef`, `tools.digest`, `tools.protocolVersion`, and `remoteTools.app`.
    - Naming acts as the discovery index; the stub reads `tools.catalogRef` to load the full catalog from Config.

## Nacos UI — what changes when tools are enabled

The screenshots below show the same `TextService` provider in two states. The difference is whether `@Tool` is enabled
and allowed for publishing.

### 1) Dubbo metadata only (no tools published)

When `@Tool` annotations are commented out, Dubbo still registers the service and publishes its own metadata (group
`dubbo`). You can see the interface, method names, and parameter type names required for
`GenericService.$invoke(...)`. This is enough for Dubbo to **invoke** the RPC, but there is no semantic tool surface for
an LLM yet.

![TextService registered without tools](assets/TextServiceNoTool.png)

### 2) Dubbo metadata + tool semantics (tools published)

When `@Tool` annotations are enabled and the allowlist/policy permits exposure, the provider publishes a
`ToolCatalogDocument` to Nacos Config (group `tools` in the examples; controlled by
`remote-tools.provider.nacos.group`, default `DEFAULT_GROUP`) and advertises it in Nacos Naming via:

- `tools.catalogRef` (points to the catalog)
- `tools.digest` (content hash)
- `tools.protocolVersion`
- `remoteTools.app`

That catalog is the **semantic layer**: tool name, description, JSON schema, exposure policy, and tags. This is what
the LLM consumes to understand *what the tool does* and *how to call it*.

![TextService registered with tools](assets/TextServiceWithTools.png)

> In short: Dubbo metadata tells the runtime **how** to invoke a method; the tool catalog tells the LLM **what** the
> tool is and **how** to use it. Both layers are required for a remote tool that is both executable and intelligible.

## Key runtime components

- `ToolDescriptor` and `ToolCatalogDocument` (core semantic model)
- `ToolCatalogCodec` (deterministic JSON encoding)
- `RemoteToolCatalog` (provider-scoped in-memory catalog)
- `RemoteToolCallbackProvider` (dynamic `ToolCallbackProvider`)
- `RemoteDubboToolCallback` (schema validation, mapping, invocation)
- `ToolArgsMapper` (JSON input -> Object[] args)
- `DubboGenericInvoker` (cached `GenericService` references + invocation)
- `ErrorEnvelopeUtils` / `RemoteToolsErrorEnvelope` (standard error payload)

## Naming and tool visibility

- Tool display names are prefixed as `<providerApp>::<toolName>` for LLM-facing lists.
- The canonical invocation name remains `toolName` inside the descriptor.
- Tools are hidden by default (`Policy.exposedByDefault()` returns `false`).
- Allow lists and package prefix rules can be used to control exposure.

## Validation, ToolContext, and errors

- `ToolArgsMapper` validates input size and JSON schema before building arguments.
- The provider generator adds a `requires-tool-context` tag when a tool accepts `ToolContext`.
- `RemoteDubboToolCallback` enforces that tag and maps `ToolContext` into RPC attachments.
- Errors are returned as `RemoteToolsErrorEnvelope` JSON.

## Caching and hot reload

- JSON schema parsing is cached (bounded) via `JacksonUtils`.
- `DubboGenericInvoker` caches `GenericService` references by interface/group/version.
- Catalogs are updated on Nacos config changes without restarting the consumer.

## Production notes

This repository is a PoC and intentionally omits several production hardenings (timeouts, circuit breakers, authz,
observability, and contract tests). See `docs/design-considerations.md` for the full list and rationale.
