# FlowStream — Planejamento do Projeto

> **Status:** Fase 7 concluída (blueprint Azure: Bicep AKS/ACR/Key Vault/PostgreSQL/Redis + overlay K8s Azure + CD manual GitHub Actions; hardening: CORS allowlist + security headers no gateway; carga k6 + checklist segurança/benchmark). Roadmap 0–7 entregue.
> **Data base:** 2026-12-27  
> **Nome:** FlowStream — Plataforma de Integração e Processamento de Eventos

## 1. Objetivo

Demonstrar capacidade prática de:
- desenvolver **sistemas distribuídos** (microsserviços, mensageria, consistência eventual);
- trabalhar com **grandes volumes de dados** (eventos assíncronos + lotes CSV/JSON);
- construir **aplicações escaláveis e observáveis** (Kafka consumer groups, métricas, tracing, health checks).

O FlowStream recebe eventos de diferentes sistemas, processa informações, identifica inconsistências e disponibiliza resultados em um painel operacional.

## 2. Escopo Funcional

### 2.1 Gerenciamento de integrações
- Cadastro de fontes de dados (REST, API externa, arquivo CSV/JSON).
- Configuração de integrações (endpoint, autenticação, schema esperado, política de retry).
- Consumo de APIs externas (conectores).
- Recebimento de eventos.
- Monitoramento de integrações (`ACTIVE`, `DEGRADED`, `PAUSED`, `ERROR`).

### 2.2 Processamento de eventos
- Recebimento de eventos via REST (`POST /api/v1/events`).
- Publicação no Kafka (via Transactional Outbox, sem dual-write).
- Processamento assíncrono por consumers.
- Validação e transformação para modelo canônico.
- Controle de duplicidade (idempotência).
- Tratamento de falhas (retry escalonado + DLQ).
- Reprocessamento de mensagens (replay auditado).

### 2.3 Processamento de dados (lotes)
- Importação de arquivos CSV e JSON.
- Processamento em lotes com Spring Batch (chunk, skip/retry).
- Validação de registros.
- Identificação de inconsistências.
- Persistência dos resultados e relatório por execução.

### 2.4 Monitoramento
- Volume de eventos processados.
- Eventos com falha.
- Tempo médio de processamento.
- Throughput.
- Status dos microsserviços.
- Histórico de execuções.

## 3. Arquitetura

### 3.1 Visão macro

```text
[React + TypeScript (Painel)]
            |
            v
[Spring Cloud Gateway]  (JWT, rate limit, CORS, correlation-id)
   |        |        |        |
   v        v        v        v
[api]  [integration] [processing] [notification]   (Spring Boot services)
   \        |   \      /   |      /
    \       |    \    /    |     /
     +------|----- Kafka (eventos assíncronos) ----+
            |           |           |
       PostgreSQL     MongoDB      Redis
     (transacional) (documentos) (cache/idempotência/rate-limit)
```

### 3.2 Responsabilidades dos serviços

| Serviço | Responsabilidade principal |
|---|---|
| `gateway-service` | Entrada única, roteamento, JWT relay, CORS, rate limit (Redis), `X-Correlation-Id` |
| `api-service` | Organizações/usuários/RBAC, cadastro de fontes e integrações, dashboards/leitura, auditoria |
| `integration-service` | Ingestão REST (`202 Accepted`), conectores externos, gravação transacional + Outbox, relay para Kafka |
| `processing-service` | Consumers Kafka, idempotência, validação/transformação, inconsistências, DLQ/replay, Spring Batch (CSV/JSON) |
| `notification-service` | Consumo de alertas/falhas/DLQ, disparo de notificações/webhooks, deduplicação |

Detalhes: [docs/02-arquitetura.md](docs/02-arquitetura.md) e [docs/03-contratos-e-topicos.md](docs/03-contratos-e-topicos.md).

## 4. Stack Tecnológica

| Camada | Tecnologia | Responsabilidade |
|---|---|---|
| Backend | Java 21 LTS, Spring Boot 3.4.x | Construção dos microsserviços |
| Gateway | Spring Cloud Gateway | Roteamento e políticas de borda |
| Dados relacionais | Spring Data JPA + PostgreSQL 17 + Flyway | Transacional, outbox, batch metadata, auditoria |
| Dados documentais | Spring Data MongoDB + MongoDB 8 | Payloads brutos/processados, inconsistências |
| Mensageria | Spring Kafka + Apache Kafka (KRaft) | Eventos assíncronos |
| Batch | Spring Batch | Importação/processamento CSV/JSON |
| Comunicação síncrona | OpenFeign / RestClient | Integrações entre serviços / APIs externas |
| Resiliência | Resilience4j | Circuit Breaker, Retry, timeout |
| Cache/controle | Redis 7 | Idempotência, cache, rate limit |
| Frontend | React + TypeScript + Vite | Painel de monitoramento e administração |
| Testes | JUnit 5, Mockito, Spring Boot Test, MockMvc, Testcontainers, Playwright | Qualidade automatizada |
| Observabilidade | OpenTelemetry, Micrometer/Prometheus, Grafana, Actuator | Logs/métricas/tracing/health |
| Infra/Entrega | Docker, Docker Compose, GitHub Actions, SonarQube, Kubernetes, Azure | Execução local, CI/CD e evolução cloud |

## 5. Conceitos de Sistemas Distribuídos (obrigatórios)

| Conceito | Como será implementado |
|---|---|
| **Event-driven architecture** | Fluxos principais por eventos Kafka (`raw`, `processed`, `retry`, `dlq`, `alerts`) |
| **Idempotência** | `Idempotency-Key` na ingestão + chave de deduplicação (`orgId + idempotencyKey`) com Redis (fast-path) e UNIQUE no PostgreSQL (garantia durável) |
| **Retry & Dead Letter Queue** | Erros transitórios → tópicos `retry.1m`/`retry.5m`; esgotamento/erro permanente → `dlq`; replay auditado |
| **Circuit Breaker** | Resilience4j nos conectores externos (open/half-open/closed), marcando integração como `DEGRADED` |
| **Consistência eventual** | Estados explícitos do evento (`RECEIVED → PUBLISHED → PROCESSING → PROCESSED/INCONSISTENT/RETRYING/DLQ/REQUEUED`) |
| **Outbox Pattern** | Gravação de negócio + `outbox_events` na mesma transação; relay publica no Kafka e marca `SENT` |
| **Consumer groups** | `group.id` por serviço consumidor; múltiplas instâncias dividem partições |
| **Observabilidade distribuída** | Correlation/trace ID propagado REST→Kafka→consumers; métricas Prometheus; dashboards Grafana; logs JSON |

## 6. Segurança (requisitos obrigatórios)

- Spring Security + OAuth2 Resource Server / JWT.
- RBAC (`ADMIN`, `INTEGRATION_MANAGER`, `OPERATOR`, `VIEWER`).
- Controle de acesso por organização (`organizationId` da claim do token, aplicado em todas as consultas).
- Bean Validation em DTOs.
- Proteção contra SQL Injection (Spring Data/JPA parametrizado, sem SQL concatenado).
- CORS configurado explicitamente.
- Rate limiting (Gateway + Redis).
- Gestão segura de segredos (variáveis de ambiente; `.env` fora do Git; Key Vault em cloud).
- Auditoria de operações (append-only).

Detalhes: [docs/04-seguranca-observabilidade.md](docs/04-seguranca-observabilidade.md).

## 7. Observabilidade

- Logs estruturados (JSON) com `traceId`, `correlationId`, `organizationId`, `eventId`.
- Métricas de aplicação/negócio (Micrometer → Prometheus).
- Tracing distribuído (OpenTelemetry, W3C `traceparent`).
- Health checks (`/actuator/health/liveness`, `/actuator/health/readiness`).
- Dashboards Grafana.
- Identificação de falhas entre serviços (traces + métricas + DLQ).

## 8. Estratégia de Testes

| Tipo | Ferramentas | Meta |
|---|---|---|
| Unitários | JUnit 5, Mockito, AssertJ | **>= 70%** cobertura em domínio/aplicação |
| Integração | Spring Boot Test, MockMvc, Testcontainers | Cobrir **todos os fluxos críticos** (outbox, idempotência, retry/DLQ, batch, isolamento multi-tenant) |
| E2E | Playwright | Fluxos principais do usuário no painel |
| Segurança | Spring Security Test + MockMvc | Autenticação, autorização, acesso indevido, isolamento entre organizações |
| Estática | SonarQube / SpotBugs / ESLint | Quality gate no CI |

Fluxos críticos mínimos: ingestão+outbox atômico, relay Kafka, deduplicação, retry→DLQ, replay auditado, batch CSV/JSON com inconsistências, circuit breaker, isolamento multi-tenant.  
Detalhes: [docs/05-estrategia-testes.md](docs/05-estrategia-testes.md).

## 9. CI/CD e Entrega

- Dockerfile por serviço (multi-stage) e Docker Compose para ambiente local.
- GitHub Actions: build, testes, cobertura, análise estática.
- SonarQube no pipeline (quality gate).
- Versionamento Git com branches por feature/fase e Pull Requests (`main` protegida).
- Documentação de instalação: [docs/07-instalacao-local.md](docs/07-instalacao-local.md).

Pipeline base (Fase 0): `.github/workflows/ci.yml` (sanity). Evolui para build/test/sonar nas fases seguintes.

## 10. Estrutura do Repositório (monorepo)

```text
FlowStream/
├── services/
│   ├── gateway-service/
│   ├── api-service/
│   ├── integration-service/
│   ├── processing-service/
│   └── notification-service/
├── frontend/                 # React + TypeScript
├── infra/
│   ├── docker/
│   ├── monitoring/           # Prometheus, Grafana, OTel Collector
│   ├── k8s/
│   └── azure/
├── docs/                     # Planejamento, contratos, ADRs
│   └── adr/
├── .github/workflows/
├── docker-compose.yml        # Infra local (Fase 1)
├── .env.example
└── PLANNING.md
```

## 11. Roadmap (fases)

| Fase | Entrega | Critério de pronto |
|---|---|---|
| 0 | Fundação e planejamento (este documento, docs, ADRs, estrutura) | Repo público + planejamento revisado |
| 1 | Infra local (docker-compose) + observabilidade base + CI | `docker compose up` saudável |
| 2 | Gateway + API Service + Segurança (JWT/RBAC/multi-tenant) | Testes auth/RBAC/multi-tenant verdes — **concluída em 2026-12-27** (`mvn verify` verde: decoders JWT, correlation-id, RBAC, isolamento de tenant, auditoria, ProblemDetail) |
| 3 | Ingestão + Outbox + Kafka + conectores (Resilience4j) | Evento `202` chega ao Kafka (Testcontainers) — **concluída em 2026-12-27**: E2E com broker Kafka real valida envelope canônico, headers, `SENT/PUBLISHED` (EmbeddedKafka por padrão em qualquer ambiente; variante PostgreSQL+Kafka via Testcontainers executável com `-Dflowstream.e2e=true`; nota: docker-java/npipe do Docker Desktop pode falhar intermitentemente em alguns Windows) |
| 4 | Processing (consumers, idempotência, retry/DLQ, replay) + Spring Batch | Reenvio não duplica; DLQ/replay OK |
| 5 | Notification + Frontend React/TS + Playwright E2E | Fluxo completo pela UI |
| 6 | Kubernetes (manifests/Helm, probes, HPA) | Sobe em cluster local (kind/k3d) |
| 7 | Azure + hardening (Key Vault, observabilidade cloud, carga) | Deploy reproduzível + benchmark |

Detalhes: [docs/06-roadmap.md](docs/06-roadmap.md).

## 12. Riscos e decisões

- **Dual-write** evitado por Outbox (ADR-0003).
- **Duplicidade** tratada como normal (at-least-once) via idempotência (ADR-0004).
- **Complexidade operacional** mitigada por monorepo + docker-compose + evolução por fases (ADR-0001).
- Decisões registradas em `docs/adr/` (ADR-0001..0006).
