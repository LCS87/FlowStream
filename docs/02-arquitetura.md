# 02 — Arquitetura

## Visão Geral

Arquitetura de **microsserviços orientados a eventos** em monorepo, com fronteiras claras de domínio e propriedade exclusiva dos dados (**Database / Collection per Service**).

## Responsabilidades dos Serviços

| Serviço | Porta (local) | Responsabilidade | Dono dos dados |
| --- | --- | --- | --- |
| `gateway-service` | `8080` | Roteamento, JWT relay, CORS, Redis Rate Limiter, `X-Correlation-Id` | Redis (rate limit) |
| `api-service` | `8081` | Organizações, usuários, RBAC, CRUD de fontes/integrações, auditoria e leitura de dashboards | PostgreSQL (schema `api`) |
| `integration-service` | `8082` | Ingestão REST (`202 Accepted`), conectores externos (`RestClient`/Resilience4j) e **Outbox Relay** | PostgreSQL (schema `integration`), MongoDB (`raw_events`) |
| `processing-service` | `8083` | Consumers Kafka, idempotência, validação/transformação, inconsistências, **Spring Batch** (CSV/JSON), retry/DLQ e replay | PostgreSQL (schema `processing` + tabelas Spring Batch), MongoDB (`processed_events`, `inconsistencies`), Redis |
| `notification-service` | `8084` | Consumo de falhas/DLQ/alertas e disparo de notificações/webhooks com deduplicação | PostgreSQL (schema `notification`), Redis |
| `frontend` | `5173` | SPA React + TypeScript para administração e monitoramento | — |

## Persistência Poliglota (por que cada banco existe)

- **PostgreSQL 17 (Flyway):** dados que exigem transações ACID — organizações, integrações, **`outbox_events`**, controle de idempotência persistente, metadados do Spring Batch e trilha de auditoria (`audit_logs`).
- **MongoDB 8:** payloads heterogêneos de eventos brutos e processados (`raw_events`, `processed_events`), detalhes flexíveis de inconsistências e snapshots de execução.
- **Redis 7:** controle rápido de idempotência (`SET NX EX`), rate limiting distribuído no Gateway e cache curto para agregações do dashboard.

## Padrões Distribuídos Aplicados

### 1. Transactional Outbox Pattern
Para evitar o problema clássico de *dual-write* (salvar no banco e falhar ao publicar no Kafka):

1. `integration-service` executa **uma única transação PostgreSQL** gravando o registro do evento recebido e uma linha em `outbox_events` (`status = PENDING`).
2. Um worker/relay busca linhas `PENDING` (`FOR UPDATE SKIP LOCKED`), publica no Kafka com os headers de tracing (`traceparent`, `X-Correlation-Id`) e marca como `SENT`.
3. Se o Kafka estiver indisponível, as linhas permanecem em `PENDING` e são reenviadas com backoff exponencial.

### 2. Idempotência (efeito *exactly-once*)
O Kafka garante entrega *at-least-once*. Por isso o `processing-service` aplica verificação em duas camadas:

1. **Fast-path no Redis:** `SET idemp:{orgId}:{idempotencyKey} "1" NX EX 86400`.
2. **Garantia durável no PostgreSQL:** tabela `processed_events` com constraint `UNIQUE (organization_id, idempotency_key)`.

Mensagens repetidas são confirmadas (commit do offset) sem duplicar efeito colateral e contabilizadas na métrica `flowstream_events_duplicate_total`.

### 3. Retry Escalonado e Dead Letter Queue (DLQ)
Erros são classificados em duas categorias:
- **Transitórios** (timeout de rede, indisponibilidade temporária de banco/API): seguem tópicos de retry (`retry.1m` → `retry.5m` → `dlq`).
- **Permanentes** (schema inválido, regra de negócio violada, payload corrompido): vão direto para `inconsistencies` (quando erro de dado) ou `dlq` (quando erro de processamento).

O reprocessamento da DLQ é feito via endpoint autenticado (`OPERATOR`/`ADMIN`), com limite por lote e registro obrigatório em `audit_logs`.

### 4. Circuit Breaker (Resilience4j)
Aplicado nos conectores externos do `integration-service`:
- Abre após taxa de falha configurável em janela deslizante.
- Marca a integração como `DEGRADED` e emite evento de alerta.
- Retenta automaticamente em estado `HALF_OPEN`.

### 5. Consistência Eventual (ciclo de vida do evento)
A UI e a API exibem explicitamente o estado real do evento:

```text
RECEIVED → PUBLISHED → PROCESSING → PROCESSED
                                  ↘ INCONSISTENT
                                  ↘ RETRYING → DLQ → REQUEUED
```

### 6. Consumer Groups e Escalabilidade Horizontal
- Chave de partição: `organizationId:sourceId` (preserva ordem por fonte dentro da organização e evita hot-partition entre clientes).
- Múltiplas instâncias do `processing-service` compartilham o mesmo `group.id` para escalar consumo conforme o número de partições.

## Fluxo Ponta a Ponta (Evento REST)

```mermaid
sequenceDiagram
    participant C as Sistema Cliente
    participant GW as gateway-service
    participant INT as integration-service
    participant PG as PostgreSQL (Outbox)
    participant K as Kafka
    participant PROC as processing-service
    participant M as MongoDB
    participant R as Redis
    participant N as notification-service

    C->>GW: POST /api/v1/events (JWT + Idempotency-Key)
    GW->>INT: Encaminha + X-Correlation-Id
    INT->>PG: TX: salva evento + outbox_events (PENDING)
    INT-->>C: 202 Accepted (eventId, status=RECEIVED)

    INT->>PG: Relay lê PENDING (SKIP LOCKED)
    INT->>K: Publica em flowstream.events.raw
    INT->>PG: Atualiza outbox_events (SENT)

    K->>PROC: Consome evento
    PROC->>R: SET NX EX idempotência
    PROC->>PG: Garante UNIQUE (org, idempotency_key)
    alt Válido
        PROC->>M: Salva processed_events
        PROC->>K: Publica em flowstream.events.processed
    else Inconsistente / Falha permanente
        PROC->>M: Salva inconsistencies
        PROC->>K: Publica em flowstream.events.dlq
        K->>N: Consome alerta e notifica
    end
```
