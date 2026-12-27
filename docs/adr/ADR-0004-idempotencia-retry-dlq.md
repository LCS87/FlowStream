# ADR-0004 — Idempotência em Duas Camadas, Retry Escalonado e DLQ

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
Como o Kafka entrega mensagens em modo *at-least-once*, reentregas e falhas transitórias são esperadas em sistemas distribuídos.

## Decisão
- Idempotência combinando **Redis `SET NX EX`** (baixa latência) e **constraint `UNIQUE (organization_id, idempotency_key)`** no PostgreSQL (garantia durável).
- Tópicos de retry escalonados (`retry.1m`, `retry.5m`) para erros transitórios.
- **Dead Letter Queue (`flowstream.events.dlq`)** para erros permanentes ou tentativas esgotadas, com replay manual auditado.

## Consequências
- **Positivas:** efeito *exactly-once* prático sem travar o consumo em falhas isoladas.
- **Negativas:** exige operação consciente da DLQ e classificação correta entre erro transitório e permanente.
