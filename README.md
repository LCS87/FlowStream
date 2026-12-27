# FlowStream

**Plataforma Distribuída de Integração e Processamento de Eventos**

Recebe eventos e lotes de múltiplos sistemas, valida e transforma informações, identifica inconsistências, garante entrega confiável e expõe observabilidade completa de ponta a ponta.

> **Status do projeto:** **Fase 3 concluída** — além do gateway e do api-service, o `integration-service` está implementado: ingestão `POST /api/v1/events` com `202` + `Idempotency-Key`, dedupe por tenant, Outbox transacional (`received_events` + `outbox_events` na mesma TX), relay Kafka com `FOR UPDATE SKIP LOCKED` e headers de contrato, conectores externos com Retry/Circuit Breaker (Resilience4j) marcando `DEGRADED` + alerta em `flowstream.alerts`. Verificado por E2E com broker Kafka real. Próxima fase: processing (consumers, idempotência, retry/DLQ, Spring Batch). Veja o [roadmap](docs/06-roadmap.md).

---

## 🎯 Por que este projeto existe

O **FlowStream** demonstra engenharia prática de **sistemas distribuídos e alta escala** além de um CRUD tradicional — aplicando padrões reais de produção:

1. **Event-Driven Architecture** (Apache Kafka em modo KRaft)
2. **Transactional Outbox Pattern** (publicação confiável sem dual-write)
3. **Idempotência** ponta a ponta (Redis + restrição única persistente)
4. **Retry com backoff & Dead Letter Queue (DLQ)** com reprocessamento auditável
5. **Circuit Breaker & Retry** (Resilience4j) em integrações externas
6. **Eventual Consistency** explícita e rastreável por estado
7. **Consumer Groups** para escalabilidade horizontal
8. **Observabilidade distribuída** (OpenTelemetry + Prometheus + Grafana + logs estruturados)

---

## 🏗️ Arquitetura (Visão Macro)

```mermaid
flowchart TB
    subgraph Client["Frontend — React + TypeScript"]
        UI["Painel de Monitoramento · Integrações · Lotes · DLQ · Auditoria"]
    end

    GW["Spring Cloud Gateway\n(JWT · Rate Limit · CORS · Correlation ID)"]

    subgraph Services["Microsserviços — Java 21 · Spring Boot 3.4"]
        API["api-service\n(Auth/RBAC · Fontes · Dashboards · Auditoria)"]
        INT["integration-service\n(Ingestão REST · Conectores · Outbox)"]
        PROC["processing-service\n(Kafka Consumers · Validação · Spring Batch · DLQ)"]
        NOTIF["notification-service\n(Alertas · Webhooks · Falhas)"]
    end

    KAFKA[["Apache Kafka (KRaft)\nEventos · Retry · DLQ"]]

    subgraph Data["Persistência Poliglota"]
        PG[("PostgreSQL 17\nTransacional · Outbox · Batch · Audit")]
        MONGO[("MongoDB 8\nPayloads · Inconsistências · Snapshots")]
        REDIS[("Redis 7\nIdempotência · Cache · Rate Limit")]
    end

    subgraph Obs["Observabilidade"]
        OTEL["OpenTelemetry"]
        PROM["Prometheus"]
        GRAF["Grafana"]
    end

    UI -->|HTTPS / JSON| GW
    GW --> API & INT & PROC
    GW --> REDIS

    API --> PG & REDIS
    INT --> PG & MONGO
    INT -->|Outbox Relay| KAFKA
    KAFKA --> PROC
    KAFKA --> NOTIF
    PROC --> PG & MONGO & REDIS
    NOTIF --> PG & REDIS

    Services -.-> OTEL
    Services -.-> PROM --> GRAF
```

Detalhamento completo em [docs/02-arquitetura.md](docs/02-arquitetura.md).

---

## 🛠️ Stack Tecnológica

| Camada | Tecnologia |
| --- | --- |
| **Linguagem & Framework** | Java 21 LTS · Spring Boot 3.4.x · Spring Cloud 2024.0.x |
| **API Gateway** | Spring Cloud Gateway + Redis Rate Limiter |
| **Mensageria** | Apache Kafka (KRaft) · Spring Kafka |
| **Processamento em Lote** | Spring Batch (CSV / JSON) |
| **Comunicação & Resiliência** | RestClient / OpenFeign · Resilience4j (Circuit Breaker, Retry) |
| **Persistência** | PostgreSQL 17 + Flyway · MongoDB 8 · Redis 7 |
| **Frontend** | React · TypeScript · Vite |
| **Segurança** | Spring Security · OAuth2 Resource Server (JWT) · RBAC · Multi-tenancy |
| **Testes** | JUnit 5 · Mockito · Spring Boot Test · MockMvc · Testcontainers · Playwright |
| **Observabilidade** | OpenTelemetry · Prometheus · Grafana · Logs JSON · Actuator |
| **Infra & CI/CD** | Docker · Docker Compose · GitHub Actions · SonarQube · Kubernetes · Azure |

---

## 📁 Estrutura do Repositório

```text
FlowStream/
├── services/
│   ├── gateway-service/        # Spring Cloud Gateway
│   ├── api-service/            # Identidade, RBAC, integrações, leitura e auditoria
│   ├── integration-service/    # Ingestão REST, conectores externos e Outbox
│   ├── processing-service/     # Consumers Kafka, validação, Spring Batch e DLQ
│   └── notification-service/   # Alertas, webhooks e notificações de falha
├── frontend/                   # Painel React + TypeScript
├── infra/
│   ├── docker/                 # Docker Compose e configs locais
│   ├── monitoring/             # Prometheus, Grafana e OpenTelemetry Collector
│   ├── k8s/                    # Manifests Kubernetes (Fase 6)
│   └── azure/                  # Infraestrutura alvo Azure (Fase 7)
├── docs/                       # Planejamento, contratos, testes, roadmap e ADRs
│   └── adr/
└── .github/                    # Workflows CI/CD, templates de issue e PR
```

---

## 📚 Documentação de Planejamento

| Documento | Conteúdo |
| --- | --- |
| [PLANNING.md](PLANNING.md) | **Planejamento consolidado** (escopo, arquitetura, stack, padrões distribuídos, segurança, testes, CI/CD, roadmap) |
| [01 — Visão e Escopo](docs/01-visao-escopo.md) | Problema, objetivos, personas, requisitos funcionais e não funcionais, MVP |
| [02 — Arquitetura](docs/02-arquitetura.md) | Limites dos serviços, persistência poliglota, Outbox, idempotência e consistência eventual |
| [03 — Contratos e Tópicos](docs/03-contratos-e-topicos.md) | Endpoints REST, Event Envelope JSON, tópicos Kafka, retry e DLQ |
| [04 — Segurança e Observabilidade](docs/04-seguranca-observabilidade.md) | JWT/OAuth2, RBAC, multi-tenancy, auditoria, OTel, Prometheus e Grafana |
| [05 — Estratégia de Testes](docs/05-estrategia-testes.md) | Metas de cobertura, Testcontainers, Playwright e testes de segurança |
| [06 — Roadmap](docs/06-roadmap.md) | Fases 0 a 7, entregáveis e critérios de pronto (Definition of Done) |
| [07 — Instalação Local](docs/07-instalacao-local.md) | Pré-requisitos, `.env`, `docker compose up`, verificação e troubleshooting |
| [ADRs](docs/adr/) | Decisões arquiteturais registradas (`ADR-0001` a `ADR-0006`) |

---

## 🚀 Desenvolvimento Local

1. Copie `.env.example` para `.env` e ajuste os segredos locais.
2. Suba a infraestrutura: `docker compose up -d` (PostgreSQL, MongoDB, Redis, Kafka KRaft, OTel Collector, Prometheus, Grafana).
3. Verifique: Grafana em `http://localhost:3000`, Prometheus em `http://localhost:9090`.

### Serviços implementados (Fases 2–3)

- **Build e testes (Java 21 + Maven):** `mvn verify` na raiz (compila gateway, api-service e integration-service; roda testes unitários, MockMvc e o E2E Kafka).
- **Executar api-service local:** `mvn -pl services/api-service spring-boot:run` (porta `8081`; espera PostgreSQL ativo e a variável `JWT_SECRET` definida).
- **Executar gateway local:** `mvn -pl services/gateway-service spring-boot:run` (porta `8080`; espera Redis ativo e a mesma `JWT_SECRET`).
- **Executar integration-service local:** `mvn -pl services/integration-service spring-boot:run` (porta `8082`; espera PostgreSQL e Kafka ativos, com `KAFKA_BOOTSTRAP_SERVERS` e `JWT_SECRET` definidos).
- **Imagens Docker:** `docker compose build api-service gateway-service integration-service` e `docker compose up -d` sobem toda a pilha.
- **Rotas publicadas pela borda:** `/api/v1/sources`, `/api/v1/integrations` (CRUD/status no api-service; `POST /{id}/sync` no integration-service), `POST /api/v1/events` (ingestão `202`), `/api/v1/dashboards/overview`, `/api/v1/audit-logs` (ADMIN).

Os demais serviços (`integration`, `processing`, `notification`) e o frontend React entram nas Fases 3–5.

Guia completo: [docs/07-instalacao-local.md](docs/07-instalacao-local.md).

---

## 📄 Licença

MIT — veja [LICENSE](LICENSE).
