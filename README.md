# FlowStream

Plataforma de integracao e processamento de eventos distribuidos, construida para demonstrar arquitetura de microsservicos orientada a eventos com Spring Boot, Kafka, PostgreSQL/MongoDB/Redis, observabilidade e deploy em Kubernetes/Azure.

**Autor:** Leandro Costa  
**Licenca:** MIT

## Visao geral

O FlowStream recebe eventos de sistemas externos, garante ingestao confiavel (idempotencia + Outbox transacional), processa de forma assincrona com retry/DLQ, consolida dados para consulta e expoe monitoramento operacional por API e painel web.

### O que a plataforma entrega
- Cadastro de fontes e integracoes (multi-tenant por organizacao).
- Ingestao de eventos via API (`202 Accepted`) com `Idempotency-Key`.
- Publicacao confiavel em Kafka via Transactional Outbox + relay.
- Processamento assincrono com validacao, transformacao, idempotencia (Redis + PostgreSQL), retry escalonado e DLQ com replay auditado.
- Importacao de lotes CSV/JSON com relatorio por execucao.
- Notificacoes de falhas/alertas (consumo de DLQ/alerts) com dispatch de webhooks.
- Dashboard/consultas operacionais e trilha de auditoria.
- Seguranca: OAuth2 Resource Server (JWT), RBAC, isolamento por organizacao, validacao de entrada, rate limit, CORS por allowlist.
- Observabilidade: logs estruturados, metricas Prometheus/Actuator, tracing OpenTelemetry.
- Infra local (Docker Compose), manifests Kubernetes (Kustomize/kind-k3d) e blueprint Azure (Bicep/AKS).

## Arquitetura

```text
[Frontend React/TS] -> [Spring Cloud Gateway :8080]
                                  |
                    +-------------+-------------+------------------+
                    |             |             |                  |
              [api-service] [integration]  [processing]     [notification]
                 :8081         :8082          :8083             :8084
                    |             |   \        /   \                |
                    |             |    \      /     \               |
               [PostgreSQL]  [PostgreSQL] [Kafka] [Redis]    [PostgreSQL]
                    |             |         |        \
                 [Redis]          +----> [Outbox]   [PostgreSQL]

Infra de apoio: MongoDB (provisionado), Prometheus, Grafana, OTel Collector.
```

### Fluxo principal (evento)
1. Cliente chama `POST /api/v1/events` no Gateway com JWT + `Idempotency-Key`.
2. `integration-service` valida, aplica dedupe por `(organization_id, idempotency_key)` e grava `received_events` + `outbox_events` na mesma transacao.
3. Relay do Outbox publica em `flowstream.events.raw` (Kafka) com headers de rastreio/contrato e marca envio.
4. `processing-service` consome (consumer group), aplica idempotencia (Redis fast-path + unique no PostgreSQL), valida/transforma e publica `processed`.
5. Falha transitoria -> retry (`retry.1m`, `retry.5m`); falha permanente/estouro -> `flowstream.events.dlq` + registro de inconsistencia/DLQ.
6. `notification-service` consome DLQ/alerts, deduplica e dispara webhooks configurados.
7. Operador consulta status/DLQ/inconsistencias/dashboard e pode solicitar replay auditado.

## Stack

| Camada | Tecnologias |
|---|---|
| Linguagem/Runtime | Java 21, Maven (monorepo) |
| Backend | Spring Boot 3.4.x, Spring Cloud Gateway, Spring Security (OAuth2 Resource Server/JWT), Spring Data JPA, Spring Kafka, Spring Validation, Actuator |
| Resiliencia | Resilience4j (retry/circuit breaker nos conectores) |
| Dados | PostgreSQL 17 (Flyway), Redis 7, MongoDB 8 (infra), Kafka (KRaft) |
| Frontend | React + TypeScript + Vite, Playwright (E2E smoke) |
| Observabilidade | Micrometer/Prometheus, Grafana, OpenTelemetry Collector (OTLP) |
| Infra/Entrega | Docker Compose, Kubernetes (Kustomize, HPA, probes), Bicep (Azure), GitHub Actions (CI + CD manual) |
| Testes | JUnit 5, Mockito, Spring Boot Test, MockMvc, Spring Kafka Test/EmbeddedKafka, H2 (testes JPA), k6 (carga) |

## Estrutura do repositorio

```text
.
├── .github/workflows/          # CI (build/test) e CD Azure (manual)
├── docs/                       # Arquitetura, contratos, seguranca, roadmap, ADRs
├── frontend/                   # Painel React + TypeScript (Vite)
├── infra/
│   ├── azure/                  # Bicep (blueprint)
│   ├── k8s/                    # Kustomize base + overlay azure + kind-config
│   ├── monitoring/             # Prometheus/Grafana
│   └── otel/                   # OpenTelemetry Collector
├── load-tests/k6/              # Script de carga
├── services/
│   ├── gateway-service/        # Borda: rotas, JWT, CORS, rate limit, headers
│   ├── api-service/            # CRUD fontes/integracoes, auditoria, dashboard
│   ├── integration-service/    # Ingestao, outbox, relay Kafka, conectores
│   ├── processing-service/     # Consumers, idempotencia, retry/DLQ, lotes
│   └── notification-service/   # Consumo DLQ/alerts, webhooks
├── docker-compose.yml
├── pom.xml                     # Agregador Maven
└── .env.example
```

## Servicos e portas

| Servico | Porta | Responsabilidade |
|---|---:|---|
| gateway-service | 8080 | Entrada unica, JWT na borda, CORS allowlist, rate limit (Redis), roteamento, correlation-id |
| api-service | 8081 | Fontes, integracoes, dashboard overview, auditoria (RBAC) |
| integration-service | 8082 | `POST /events` (202), dedupe, Outbox + relay Kafka, sync de conector (Resilience4j) |
| processing-service | 8083 | Consumo Kafka, idempotencia, validacao/transformacao, retry/DLQ/replay, lotes CSV/JSON |
| notification-service | 8084 | Consumo de DLQ/alerts, persistencia/dedupe, webhooks |
| frontend (Vite) | 5173 | Painel web |

## API (rotas via gateway)

Base: `http://localhost:8080/api/v1` (exige `Authorization: Bearer <jwt>`; health/info publicos).

| Metodo | Rota | Descricao | Acesso |
|---|---|---|---|
| POST/GET/PATCH/DELETE | `/sources/**` | CRUD de fontes | ADMIN / INTEGRATION_MANAGER (leitura: VIEWER+) |
| POST/GET/PATCH/DELETE | `/integrations/**` | CRUD de integracoes | ADMIN / INTEGRATION_MANAGER |
| POST | `/integrations/{id}/sync` | Dispara sync do conector | ADMIN / INTEGRATION_MANAGER / OPERATOR |
| POST | `/events` | Ingestao de evento (202, requer `Idempotency-Key`) | autenticado (org do token) |
| GET | `/events/{eventId}` | Status do evento processado | autenticado (org) |
| GET | `/inconsistencies` | Lista inconsistencias | autenticado (org) |
| GET | `/dlq` | Lista DLQ | autenticado (org) |
| POST | `/dlq/{id}/replay` | Reprocessa item da DLQ (auditado) | ADMIN / OPERATOR |
| POST | `/batches` | Importa lote CSV/JSON | ADMIN / INTEGRATION_MANAGER / OPERATOR |
| GET | `/batches/{id}` | Resultado do lote | autenticado (org) |
| GET | `/notifications` | Lista notificacoes | autenticado (org) |
| POST/GET | `/notification-channels/**` | Canais de webhook | ADMIN / INTEGRATION_MANAGER |
| GET | `/dashboards/overview` | KPIs consolidados | autenticado (org) |
| GET | `/audit-logs` | Auditoria | ADMIN |

Detalhes: `docs/03-contratos-e-topicos.md`.

## Topicos Kafka

| Topico | Finalidade |
|---|---|
| `flowstream.events.raw` | Eventos ingeridos (publicados pelo relay do Outbox) |
| `flowstream.events.retry.1m` | Retry (1 min) |
| `flowstream.events.retry.5m` | Retry (5 min) |
| `flowstream.events.dlq` | Dead Letter Queue |
| `flowstream.events.processed` | Eventos processados com sucesso |
| `flowstream.alerts` | Alertas operacionais (ex.: conector degradado) |

## Seguranca

- **Autenticacao:** OAuth2 Resource Server (JWT). Dev: HMAC via `JWT_SECRET`; prod: issuer/JWKS (`JWT_ISSUER_URI`).
- **RBAC:** `ADMIN`, `INTEGRATION_MANAGER`, `OPERATOR`, `VIEWER` (claim `roles`).
- **Multi-tenancy:** `organization_id` do token aplicado em consultas/mutacoes.
- **Validacao:** Bean Validation nos DTOs; erros em RFC 7807 (`ProblemDetail`).
- **Borda:** CORS allowlist (`CORS_ALLOWED_ORIGINS`), rate limit Redis, security headers, `X-Correlation-Id`.
- **Dados:** queries parametrizadas (Spring Data), Flyway, Outbox transacional.
- **Segredos:** variaveis de ambiente (`.env` fora do git); Key Vault no Azure.

## Observabilidade

- Health: `/actuator/health/liveness` e `/actuator/health/readiness`.
- Metricas: `/actuator/prometheus` (Micrometer) -> Prometheus/Grafana (`infra/monitoring`).
- Tracing/logs: OpenTelemetry Collector (`infra/otel`, OTLP); logs estruturados com contexto.
- Local: Grafana `http://localhost:3000` (admin/admin), Prometheus `http://localhost:9090`.

## Como executar

### Pre-requisitos
- Git, Docker Desktop (Compose v2)
- Java 21 + Maven 3.9+
- Node.js 22+ (frontend)

### 1) Configurar ambiente
```powershell
Copy-Item .env.example .env
# Ajuste segredos (POSTGRES_PASSWORD, JWT_SECRET, etc.)
```

### 2) Subir infraestrutura
```powershell
docker compose up -d
docker compose ps
```
Sobe Postgres, Mongo, Redis, Kafka (KRaft), OTel Collector, Prometheus e Grafana.

### 3) Rodar os servicos (local)
```powershell
mvn -B -DskipTests package
mvn -pl services/api-service spring-boot:run
mvn -pl services/gateway-service spring-boot:run
mvn -pl services/integration-service spring-boot:run
mvn -pl services/processing-service spring-boot:run
mvn -pl services/notification-service spring-boot:run
```
(Em terminais separados; defina `JWT_SECRET` no ambiente.)

### 4) Rodar o frontend
```powershell
cd frontend
npm install
npm run dev
```
Acesse `http://localhost:5173` e informe um JWT com claims `sub`, `organization_id`, `roles`.

### 5) Subir tudo via Docker Compose
```powershell
docker compose build
docker compose up -d
```

## Kubernetes (local)

Manifests em `infra/k8s/base` (Kustomize), validados com `kubectl kustomize`.

```bash
kind create cluster --name flowstream --config infra/k8s/kind-config.yaml
# build das imagens (raiz) + kind load docker-image ...
kubectl apply -k infra/k8s/base
```
Acesso: Gateway `http://localhost:8080` (NodePort 30080), Frontend `http://localhost:5173` (30081).

## Azure (blueprint)

- Guia: `docs/08-deploy-azure-hardening.md`
- IaC: `infra/azure/main.bicep` (ACR, AKS, Key Vault, PostgreSQL Flexible Server, Redis, Log Analytics)
- Overlay K8s: `infra/k8s/overlays/azure`
- CD manual: `.github/workflows/cd-azure.yml` (OIDC -> ACR -> AKS)

## Testes e qualidade

```powershell
# Backend (unit + integration + E2E Kafka embarcado)
mvn -B verify

# Frontend
cd frontend; npm run build
cd frontend; npm run test:e2e   # Playwright smoke

# Carga (k6)
k6 run -e BASE_URL=http://localhost:8080 -e TOKEN=<jwt> load-tests/k6/ingest-and-query.js
```

CI (`.github/workflows/ci.yml`): build + verify (Java 21) e checagem de sanidade. CD Azure manual separado.

## Variaveis de ambiente

Ver `.env.example`. Principais: `POSTGRES_*`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST/PORT/PASSWORD`, `JWT_SECRET` / `JWT_ISSUER_URI`, `CORS_ALLOWED_ORIGINS`, `OTEL_EXPORTER_OTLP_ENDPOINT`.

## Documentacao

- `docs/01-visao-escopo.md` - visao e escopo
- `docs/02-arquitetura.md` - arquitetura
- `docs/03-contratos-e-topicos.md` - contratos REST e topicos Kafka
- `docs/04-seguranca-observabilidade.md` - seguranca e observabilidade
- `docs/05-estrategia-testes.md` - estrategia de testes
- `docs/06-roadmap.md` - roadmap
- `docs/07-instalacao-local.md` - instalacao local
- `docs/08-deploy-azure-hardening.md` - deploy Azure e hardening
- `docs/09-checklist-seguranca-carga.md` - checklist de seguranca e carga
- `docs/adr/` - decisoes arquiteturais (ADR-0001..0006)

## Licenca

MIT - Copyright (c) 2026 Leandro Costa. Ver [LICENSE](LICENSE).
