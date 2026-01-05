# Tools Provider - Text (example)

Example provider for text processing tools. It uses the provider starter to publish tool semantics to Nacos.

## Tools

- `text-uppercase(UppercaseRequest) -> UppercaseResponse`
- `text-wordCount(WordCountRequest) -> WordCountResponse`

## Minimal config

Use the same pattern as the math provider: each provider publishes `tools-catalog::{appName}` and registers to the
`remote-tools-provider` discovery service.

Only `@Tool`-annotated methods that pass the allowlist/policy are published to Nacos.

## Run

```bash
mvn -pl examples/tools-provider-text spring-boot:run
```

## Business guideline

Design input DTOs that reflect business intent and are stable; the LLM runtime validates arguments against the published
JSON schema before invoking the RPC.
