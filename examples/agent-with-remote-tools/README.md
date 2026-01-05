# Agent Spring AI Gateway (example)

Gateway that loads remote tool catalogs and lets an LLM call them. It uses the stub starter for discovery and dynamic
callbacks.

## Endpoints

- `POST /api/agent/ask` -> send a prompt and allow tool calls (returns `text/plain`).
- `GET /actuator/health` -> health check.

## Startup

1. Launch the Nacos environment.
2. Start example providers.
3. Export your OpenAI API key (required for `/api/agent/ask`):
   ```bash
   export OPENAI_API_KEY=sk-...
   ```
4. Run the gateway:
   ```bash
   mvn -pl examples/agent-with-remote-tools spring-boot:run
   ```

## Notes

* Default gateway port is `8081` (see `application.yml`).
* Optional model override: `OPENAI_MODEL` (defaults to `gpt-4o`).

## Example

```bash
curl -X POST http://localhost:8081/api/agent/ask \
  -H 'Content-Type: text/plain' \
  -d 'What tools do you have?'
```
