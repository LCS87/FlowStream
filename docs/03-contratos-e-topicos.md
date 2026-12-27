# 03 — Contratos REST e Tópicos Kafka

## Convenções Gerais REST

- Prefixo versionado: `/api/v1`
- Erros padronizados em **RFC 7807 (`ProblemDetail`)**
- Headers obrigatórios / recomendados:
  - `Authorization: Bearer <jwt>`
  - `X-Correlation-Id: <uuid>` (gerado no Gateway se ausente)
  - `Idempotency-Key: <string>` (obrigatório em `POST /api/v1/events`)

## Principais Endpoints (Planejados)

### `api-service`
- `POST /api/v1/sources` · `GET /api/v1/sources` · `PATCH /api/v1/sources/{id}` — Fontes de dados
- `POST /api/v1/integrations` · `GET /api/v1/integrations` · `PATCH /api/v1/integrations/{id}/status` — Integrações
- `GET /api/v1/dashboards/overview` — KPIs agregados (volume, falhas, throughput, latência, status)
- `GET /api/v1/audit-logs` — Trilha de auditoria (paginada, `ADMIN`)

### `integration-service`
- `POST /api/v1/events` — Ingestão de evento único (`202 Accepted`)
- `POST /api/v1/integrations/{id}/sync` — Dispara coleta síncrona/assíncrona em API externa

### `processing-service`
- `POST /api/v1/batches` — Upload CSV/JSON para processamento Spring Batch (`202 Accepted`)
- `GET /api/v1/batches/{jobId}` — Status, lidos, processados, inconsistentes e falhas
- `GET /api/v1/events/{eventId}` — Status e histórico do evento
- `GET /api/v1/inconsistencies` — Consulta filtrada de inconsistências
- `GET /api/v1/dlq` — Listagem de mensagens na Dead Letter Queue
- `POST /api/v1/dlq/{messageId}/replay` — Reprocessamento individual (`OPERATOR`/`ADMIN`)

### `notification-service`
- `GET /api/v1/notifications` — Alertas recentes da organização
- `POST /api/v1/notification-channels` — Cadastro de webhook de alerta

## Event Envelope (Contrato Canônico)

```json
{
  "eventId": "0195f1b2-3d4e-7a10-9c22-0f1d2e3a4b5c",
  "eventType": "ORDER_CREATED",
  "schemaVersion": "1.0",
  "organizationId": "org_01J...",
  "sourceId": "src_erp_01",
  "idempotencyKey": "erp-order-98765-v1",
  "occurredAt": "2026-12-27T09:00:00Z",
  "ingestedAt": "2026-12-27T09:00:01Z",
  "correlationId": "corr_8a7b6c5d",
  "payload": {
    "externalId": "98765",
    "amount": 1490.50,
    "currency": "BRL"
  }
}
```

Headers Kafka obrigatórios:
- `traceparent` (W3C OpenTelemetry)
- `x-correlation-id`
- `x-organization-id`
- `x-event-type`
- `x-schema-version`
- `x-retry-count`

## Tópicos Kafka

| Tópico | Partições (dev/prod) | Chave | Produtor → Consumidor | Finalidade |
| --- | --- | --- | --- | --- |
| `flowstream.events.raw` | 3 / 12 | `orgId:sourceId` | `integration-service` → `processing-service` | Eventos brutos aceitos via REST ou conectores |
| `flowstream.events.processed` | 3 / 12 | `orgId:sourceId` | `processing-service` → `api-service` / extensões | Eventos validados e normalizados |
| `flowstream.events.retry.1m` | 3 / 6 | `orgId:sourceId` | `processing-service` → `processing-service` | Reprocessamento após 1 min (erro transitório) |
| `flowstream.events.retry.5m` | 3 / 6 | `orgId:sourceId` | `processing-service` → `processing-service` | Reprocessamento após 5 min (erro transitório) |
| `flowstream.events.dlq` | 3 / 3 | `orgId:sourceId` | `processing-service` → `notification-service` / replay | Falhas esgotadas ou permanentes |
| `flowstream.alerts` | 3 / 3 | `orgId` | `integration`/`processing` → `notification-service` | Circuit breaker aberto, pico de falhas, lote concluído |

## Política de Retry e Backoff

| Tentativa | Destino | Condição |
| --- | --- | --- |
| 1 | `flowstream.events.raw` | Consumo inicial |
| 2 | `flowstream.events.retry.1m` | Erro transitório (timeout, 5xx, lock) |
| 3 | `flowstream.events.retry.5m` | Erro transitório persistente |
| Final | `flowstream.events.dlq` | Máximo atingido ou erro permanente |
