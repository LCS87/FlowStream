# integration-service

**Fase 3 — implementado.** Ingestão e publicação confiável de eventos (porta `8082`).

Responsabilidades implementadas:

- **Ingestão REST assíncrona**: `POST /api/v1/events` exige JWT (RBAC: `ADMIN`/`INTEGRATION_MANAGER`/`OPERATOR`) e header `Idempotency-Key`; responde sempre `202 Accepted` com `eventId` e estado `RECEIVED` (ou o `eventId` original com `duplicate=true` em reenvio).
- **Idempotência de borda**: deduplicação durável por `(organization_id, idempotency_key)` (constraint UNIQUE no PostgreSQL) — tenants diferentes nunca colidem.
- **Transactional Outbox (ADR-0003)**: `received_events` + `outbox_events` gravados **na mesma transação**; nada é publicado no Kafka dentro da requisição (sem dual-write).
- **Relay Kafka** (`OutboxRelay`): batch `PENDING` com `FOR UPDATE SKIP LOCKED` (várias instâncias em paralelo), publica no tópico `flowstream.events.raw` com headers `x-correlation-id`, `x-organization-id`, `x-event-type`, `x-schema-version`, `x-retry-count` e chave de partição `orgId:sourceId`; falha de publish deixa a linha `PENDING` (nova tentativa com contador) — consistência eventual `RECEIVED → PUBLISHED`.
- **Conectores externos**: `POST /api/v1/integrations/{id}/sync` busca a API externa com **Retry + Circuit Breaker (Resilience4j)** por conector; breaker aberto marca o conector `DEGRADED` e grava alerta no outbox para `flowstream.alerts` (consumido pelo notification-service na Fase 5).
- **Segurança/erros**: mesmo modelo JWT/RBAC/multi-tenant do restante da plataforma; erros RFC 7807; Actuator health/Prometheus.

Testes (`mvn -pl services/integration-service verify`): MockMvc (401/403/400 sem chave de idempotência, 202 + evento+outbox atômicos, dedupe pela mesma chave, isolamento de tenant entre dedupes); unitários do relay (headers/estado SENT, falha mantém PENDING e persiste tentativa) e do conector (ingestão com chave estável, duplicates, breaker abre → DEGRADED + alerta no outbox, 404 de outra org); **E2E com broker Kafka real** (`EmbeddedKafkaOutboxEndToEndTests`, EmbeddedKafka KRaft, executa em qualquer ambiente incluindo CI) provando o critério de pronto: evento `202` chega ao tópico `flowstream.events.raw` com envelope canônico e headers, com outbox `SENT` e evento `PUBLISHED`. A variante com PostgreSQL 17 + Kafka reais via Testcontainers (`IngestionToKafkaEndToEndTests`) fica disponível com `-Dflowstream.e2e=true` — no GitHub Actions (Linux/Docker) ela roda; neste Windows ela pode ser pulada quando o docker-java não completa o handshake no named pipe do Docker Desktop, por isso o gate explícito.
