# processing-service

Serviço de processamento de eventos e lotes do FlowStream.

**Responsabilidades (planejado):** consumers Kafka, idempotência (Redis + PostgreSQL), validação/transformação, inconsistências, retry/DLQ + replay, Spring Batch (CSV/JSON).

- Porta local: `8083`
- Dono dos dados: PostgreSQL (schema `processing`), MongoDB (`processed_events`, `inconsistencies`), Redis
- Fase: 4 (ver [../../docs/06-roadmap.md](../../docs/06-roadmap.md))