# Tools Provider - Math (example)

Example Dubbo provider that exposes a few math tools through `@Tool` annotations. It uses the provider starter to
publish tool semantics to Nacos.

## Tools

- `math-add(AddRequest) -> AddResponse`
- `math-mul(MulRequest) -> MulResponse`

## Minimal config

```yaml
spring:
  application:
    name: tools-provider-math

dubbo:
  registry:
    address: nacos://127.0.0.1:8848
  protocol:
    name: tri

remote-tools:
  provider:
    enabled: true
    nacos:
      group: tools
    data-id-pattern: tools-catalog::{appName}
    discovery-service-name: remote-tools-provider
    allow:
      - "math-*"
```

## Run

```bash
mvn -pl examples/tools-provider-math spring-boot:run
```

## Tip

Prefer explicit tool names (e.g. `math-add`) to avoid collisions and keep discovery predictable.
