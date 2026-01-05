# Dubbo Remote Tools

This PoC adds a semantic tool layer on top of your existing Dubbo services so Spring AI can discover and call them
dynamically.

**What you get**

- **Provider extension**: a Dubbo starter where services can use `@Tool`annotation and publish semantic catalogs to
  Nacos.
- **Stub runtime**: a Spring AI starter that turns Dubbo + Nacos into a dynamic ToolCallbackProvider,and exposes remote
  tools to Spring AI.
- Remote tools over binary RPC, with
  discovery, load balancing, and scaling. **Pure Dubbo execution**: calls go through `GenericService.$invoke(...)`.

> Local semantics. Remote execution. Dubbo handles discovery, routing and reliability.

## The bridge in one paragraph

See [MethodToolCallback](https://github.com/spring-projects/spring-ai/blob/2.0.0-M1/spring-ai-model/src/main/java/org/springframework/ai/tool/method/MethodToolCallback.java)
implementation.

```java
// Semantics (what the LLM sees)
private final ToolDefinition toolDefinition;
private final ToolMetadata toolMetadata;

// Invocation (how the tool executes locally)
private final Method toolMethod;
@Nullable
private final Object toolObject;
```

Spring AI already separates **semantics** (`ToolDefinition`) from **invocation** (`Method` + object).

This project keeps that mental model:

- **Provider side**: `@Tool` annotations extend Dubbo services so `MethodToolCallback` can extract the semantics.
- **Invocation**: still Dubbo, via `GenericService.$invoke(...)`.
- **Agent/Stub side**: `RemoteToolCallbackProvider` turns the remote catalog into dynamic `ToolCallback`s.

### Minimal Provider Example

```java
public interface MathService {
    AddResponse add(AddRequest request);
    MulResponse mul(MulRequest request);
}

@DubboService
public class MathServiceImpl implements MathService {
    @Override
    @Tool(name = "math-add", description = "Adds two numbers")
    public AddResponse add(AddRequest request) {
        return new AddResponse(request.a() + request.b());
    }

    @Override
    @Tool(name = "math-mul", description = "Multiplies two numbers")
    public MulResponse mul(MulRequest request) {
        return new MulResponse(request.a() * request.b());
    }
}
```

When this service is exported, the provider publishes the tool semantics. On the consumer side the stub exposes those
tools via `RemoteToolCallbackProvider` so Spring AI can discover them dynamically.

## Quickstart (PoC / local demo)

1. Start the environment (Nacos):
   ```bash
   cd examples/environment
   docker compose up -d
   # Nacos UI: http://localhost:8080
   ```

2. Start the gateway first (so you can see the "no tools" state):
   ```bash
   export OPENAI_API_KEY=sk-...
   mvn -pl examples/agent-with-remote-tools spring-boot:run
   ```

3. Ask the gateway what tools it has (should be empty):
   ```bash
   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d 'What tools do you have?'
   ```

4. Start two instances of the math provider (each in its own terminal):
   ```bash
   mvn -pl examples/tools-provider-math spring-boot:run -Dspring-boot.run.arguments="--server.port=8082"
   mvn -pl examples/tools-provider-math spring-boot:run -Dspring-boot.run.arguments="--server.port=8083"
   ```

5. Ask again to see tools appear:
   ```bash
   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d 'What tools do you have?'
   ```

6. Start multiple instances of the text provider (each in its own terminal):
   ```bash
    mvn -pl examples/tools-provider-text spring-boot:run -Dspring-boot.run.arguments="--server.port=8091"
    mvn -pl examples/tools-provider-text spring-boot:run -Dspring-boot.run.arguments="--server.port=8092"
   ```

7. Try a few tool calls:
   ```bash
   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d 'What tools do you have?'

   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d 'What is the product of 18 and 98?'

   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d "How many words does 'Once upon a time' have?"

   curl -s -X POST http://localhost:8081/api/agent/ask \
     -H 'Content-Type: text/plain' \
     -d "Give me 'dubbo remote tools' in uppercase"
   ```

![Demo examole](./docs/assets/drt.gif)

> This is intentionally scoped as a **proof of concept**. See `docs/design-considerations.md` for risks and required
mitigations before any non-demo usage.

## Read more

* `docs/extended_readme.md` - architecture overview, Nacos UI comparison, and semantic model.
* `docs/design-considerations.md` - scope, risks, and required mitigations.
* `examples/README.md` - module overview and runtime layout.
* Official Dubbo starter quick start: [Dubbo Java SDK starter quick start](https://cn.dubbo.apache.org/en/overview/mannual/java-sdk/quick-start/starter/).
