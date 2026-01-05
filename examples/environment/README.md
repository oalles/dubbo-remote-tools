# Environment (docker-compose)

Docker compose environment to run the PoC infrastructure (Nacos).

## Quickstart

```bash
cd examples/environment
docker compose up -d
# Nacos UI: http://localhost:8080
```

## Notes

- For the PoC, Nacos runs standalone with auth disabled.
- Suggested image: `nacos/nacos-server:v3.1.1`. Ports: `8848` for UI/API.
