# Services

Microsserviços Spring Boot (Java 21, Spring Boot 3.4.x) — planejados:

- `gateway-service` — Spring Cloud Gateway (roteamento, JWT relay, CORS, rate limit, correlation-id)
- `api-service` — Identidade/RBAC, organizações, fontes/integrações, auditoria, dashboards
- `integration-service` — Ingestão REST, conectores externos, Outbox + relay Kafka
- `processing-service` — Consumers Kafka, idempotência, validação/transformação, DLQ/replay, Spring Batch
- `notification-service` — Alertas e webhooks

Cada serviço será criado como módulo Maven independente (com `mvnw`) nas fases 2–5 do roadmap.
Veja: [../PLANNING.md](../PLANNING.md) e [../docs/06-roadmap.md](../docs/06-roadmap.md).