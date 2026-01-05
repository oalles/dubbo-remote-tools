# Design Considerations — scope, risks, and minimal mitigations (PoC)

## Purpose and scope

This repository is a **proof-of-concept**. Its explicit goal is **demonstrating a minimal, working implementation
of `ToolCallback` and `ToolCallbackProvider`** that:

1. discovers tool catalogs (Nacos),
2. exposes tool definitions to Spring AI dynamically, and
3. invokes tools remotely via Dubbo `GenericService`.

**This project is not production-ready.** The document below records where the PoC is intentionally thin, what risks are
assumed, and which mitigations are minimally required before any non-demo use.

## What this PoC implements

* Dynamic catalog subscription / hot-reload (Nacos).
* `RemoteToolCallbackProvider` exposing tool callbacks to Spring AI.
* `RemoteDubboToolCallback`: parse input, map args, set RPC attachments, `GenericService.$invoke(...)`, convert result
  to JSON and emit a simple error envelope.
* Basic input validation using JSON Schema and a global max-input-size guard.

## High level design assumptions

* `exposeToLlm` defaults to **false**; providers must opt in.
* **1 DTO per input** (recommended): tools should accept one complex DTO parameter and return one DTO. See section below
  for the rationale.
* `ToolContext.context` is by default serialized into RPC attachments.

## Caches, synchronization, and concurrency

This PoC intentionally uses simple structures and caches. Recommendations and notes:

* **Schema cache**: parsing JSON Schema for validation is relatively expensive. The current PoC caches parsed
  `JsonSchema` instances in a simple `ConcurrentHashMap`. For production, add a bounded cache (size/TTL) and metrics.

* **Dubbo ReferenceConfig cache**: references to `GenericService` are held in a map keyed by `interface|group|version`.
  It is important to:
    - Bound memory usage: use an LRU or TTL (e.g., reasonable LRU size or TTL with re-checks).
    - Release/destroy references when a provider disappears or replaces its catalog (hot reload).
    - Avoid leaks during catalog updates by cleaning before re-registering.

* **RemoteToolCatalog**: uses `synchronized` methods for simplicity and integrity. This is fine for the PoC. For higher
  concurrency, migrate to finer-grained concurrent structures (ConcurrentHashMap + copy-on-write for `listAllEntries`).

* **Dubbo metadata cache (naming/config)**: the subscriber uses a local concurrent cache (ConcurrentHashMap) with TTL
  (e.g., 60s) for Dubbo metadata. This reduces paramType resolution latency and avoids repeated Nacos queries.

* **Final considerations**:
    - Document cache behavior (size, TTL, eviction policy) in deployment docs.
    - Add metrics (cache hits/misses, active reference counts) before production.

## Latency & responsiveness — explicit risk

**Why this matters.** The remote invocation path is synchronous from the LLM runtime’s perspective. Poor responsiveness
in a tool (high latency, jitter, or blocking) directly affects the LLM loop and user-facing behavior.

**Consequences of poor responsiveness:**

* Blocking the LLM loop → bad UX and stalled conversations.
* Tail-latency amplification and cascading failures (requests queuing and resource exhaustion).
* Amplified load caused by naive retries.
* Unreliable or non-deterministic agent behavior.

**Short mitigations:** enforce per-call timeouts, circuit breakers, bounded concurrency (bulkheads), limited retries
with backoff, fail-fast or degraded responses, and latency SLIs (p50/p95/p99). Prefer async/streaming patterns for
long-running operations.

## Remote-specific risks (what being remote *adds*)

These concerns exist *because* the tool is remote — some are not (or are less severe) when the tool is local.

1. **Network variability and partial failures**

    * Increased jitter, packet loss, and partition scenarios.
    * Mitigate: retries for retryable errors, circuit breakers, timeouts, have clear retry semantics.

2. **Idempotency & duplication**

    * Retries / network retries can duplicate side effects.
    * Mitigate: idempotency keys, design idempotent operations, avoid automatic retries for non-idempotent calls.

3. **Trust boundaries & security**

    * Authentication, authorization, mutual TLS, scopes, and exposure policies are required. Cross-service trust needs
      explicit control.
    * Mitigate: mTLS/TLS, JWT/OIDC for service identity, per-tool RBAC, allowlists.

4. **Schema drift & serialization mismatches**

    * Remote callers cannot compile-time check param types; schema/version mismatches cause runtime failures.
    * Mitigate: versioned catalogs, digest/protocolVersion, contract tests (golden calls).

5. **Resource management across networked clients**

    * Connection pools, sockets and reference handles must be bounded and evictable.
    * Mitigate: bounded caches, evictions, destroy references on provider removal, and metrics.

6. **Larger attack surface & operational complexity**

    * More components (registry, config, proxies) increase risk and operational burden.
    * Mitigate: defense-in-depth, hardened deployment and auditing.

7. **Distributed observability & debugging complexity**

    * Need distributed tracing and per-tool metrics to diagnose cross-service failures.
    * Mitigate: trace context propagation, correlation IDs, p50/p95/p99 metrics per tool.

## Risks shared with local tools

Many failure modes are independent of remoteness; they are about **tool quality**, not topology:

* Slow or blocking implementations produce poor UX whether local or remote.
* Bad input validation or exceptions can crash the LLM runtime.
* Contract/signature changes break consumers.
* Lack of observability makes diagnosing issues hard in any topology.

*Remote operation amplifies these problems* due to the additional complexity listed above.

## Why require **1 DTO per input** (technical rationale)

Requiring each tool to accept a single complex DTO (and return a DTO) is a pragmatic, low-cost rule that reduces
brittleness and implementation complexity:

1. **Stable JSON→RPC mapping**

    * A single DTO maps naturally to a `Map<String,Object>` or a single argument for `GenericService.$invoke`. Multiple
      parameters introduce ambiguity (positional arrays vs named objects) and fragile ordering.

2. **Avoid reliance on compiled parameter names**

    * Multiple parameters may need `-parameters` at compile time; DTOs avoid that fragility.

3. **Simpler, single JSON Schema**

    * One schema validates the entire input. With multiple parameters you must compose schemas or handle array/object
      alternatives.

4. **Easier evolution and compatibility**

    * Adding optional fields to a DTO is backward-compatible; adding/removing separate parameters is often breaking.

5. **Lower complexity in runtime mappers**

    * The argument mapper is simpler and more robust when converting a single JSON object into one argument.

6. **Idempotency and contract testing**

    * DTOs make it easier to generate and maintain contract tests and idempotency semantics.

**Practical example:**
`createOrder(CreateOrderRequest req)` (single DTO) is easier and safer than
`createOrder(String customerId, List<Item> items, boolean rush)` (multiple params where order, names, and types must be
preserved exactly).

## Items intentionally deferred (kept out to reduce PoC scope)

These are acknowledged gaps intentionally left small for the demo. For each: brief risk and recommended approach.

* **Circuit breaker / time limits / bulkheads** — risk: blocking/ cascading failure. *Recommendation:* add TimeLimiter +
  CircuitBreaker + bounded concurrency per key (interface/group/version).
* **Per-tool runtime authorization (AuthZ)** — risk: unauthorized invocations. *Recommendation:* inject a
  `ToolAuthorizationChecker` and enforce caller identity.
* **Audit & PII redaction** — risk: exfiltration of sensitive data. *Recommendation:* minimal audit trail and
  denylist/truncation for attachments.
* **Richer error model** — risk: consumers cannot respond to error types. *Recommendation:* standardized error codes (
  `VALIDATION_ERROR`, `AUTHZ_DENIED`, `UPSTREAM_TIMEOUT`, `UPSTREAM_ERROR`).
* **Observability** — risk: poor diagnosability. *Recommendation:* Micrometer metrics per tool and tracing spans.
* **Bounded Dubbo reference cache** — risk: resource leak. *Recommendation:* LRU/TTL and cleanup on provider removal.
* **Contract tests / golden calls** — risk: schema drift. *Recommendation:* automated contract verification between
  provider and stub.

## Final note (acceptance)

This document intentionally records the PoC trade-offs and the places where the implementation is thin by design. Anyone
reviewing or reusing this code should accept that the PoC demonstrates the *mechanics* (catalog → callbacks → generic
invocation) but does not provide production-grade resilience, security, or observability. If the goal shifts toward a
production-like demo, the deferred items above should be implemented and validated (especially latency controls, authZ,
auditing, contract tests, and bounded resource management).
