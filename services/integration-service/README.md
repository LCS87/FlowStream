# integration-service

Serviço de ingestão e conectores do FlowStream.

**Responsabilidades (planejado):** `POST /api/v1/events` (`202 Accepted`), conectores externos (RestClient/OpenFeign), Outbox transacional + relay Kafka, Resilience4j (Circuit Breaker/Retry).

- Porta local: `8082`
- Dono dos dados: PostgreSQL (schema `integration`), MongoDB (`raw_events`)
- Fase: 3 (ver [../../docs/06-roadmap.md](../../docs/06-roadmap.md))