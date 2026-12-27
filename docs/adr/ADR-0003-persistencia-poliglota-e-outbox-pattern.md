# ADR-0003 — Persistência Poliglota e Transactional Outbox Pattern

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
O FlowStream precisa de transações ACID (configurações, auditoria, controle de batch, outbox), armazenamento flexível de payloads heterogêneos e controle rápido de idempotência/rate limiting. Além disso, publicar direto no Kafka após salvar no banco causa o problema de *dual-write*.

## Decisão
- **PostgreSQL 17 + Flyway:** dados transacionais, `outbox_events`, `processed_events`, `audit_logs` e tabelas Spring Batch.
- **MongoDB 8:** payloads brutos/processados (`raw_events`, `processed_events`) e detalhes de inconsistências.
- **Redis 7:** idempotência fast-path (`SET NX EX`), rate limiting no Gateway e cache de dashboard.
- **Transactional Outbox Pattern** no `integration-service` para garantir consistência entre gravação e publicação no Kafka.

## Consequências
- **Positivas:** cada banco resolve o problema para o qual é melhor; zero perda silenciosa de eventos aceitos.
- **Negativas:** maior complexidade de infraestrutura e necessidade de monitoramento de `outbox_events` pendentes.
