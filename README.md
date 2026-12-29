# FlowStream

**Plataforma Distribuída de Integração e Processamento de Eventos**

Recebe eventos e lotes de múltiplos sistemas, valida e transforma informações, identifica inconsistências, garante entrega confiável e expõe observabilidade completa de ponta a ponta.

> **Status do projeto:** **Fase 7 concluída (blueprint + hardening)** — stack completa (Fases 0–6) + blueprint de deploy Azure (Bicep/AKS/ACR/Key Vault/PostgreSQL/Redis), overlay K8s Azure, workflow CD manual (GitHub Actions), hardening de borda (CORS allowlist + security headers no gateway), script de carga k6 e checklist de segurança/benchmark. Veja o [roadmap](docs/06-roadmap.md).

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

### Serviços implementados (Fases 2–7)

- **Build e testes (Java 21 + Maven):** mvn verify na raiz (compila gateway, api-service, integration-service, processing-service e notification-service; roda testes unitários, MockMvc e E2E com Kafka embarcado).
- **Executar api-service local:** mvn -pl services/api-service spring-boot:run (porta 8081; espera PostgreSQL ativo e JWT_SECRET).
- **Executar gateway local:** mvn -pl services/gateway-service spring-boot:run (porta 8080; espera Redis ativo e a mesma JWT_SECRET).
- **Executar integration-service local:** mvn -pl services/integration-service spring-boot:run (porta 8082; espera PostgreSQL e Kafka ativos).
- **Executar processing-service local:** mvn -pl services/processing-service spring-boot:run (porta 8083; espera PostgreSQL, Kafka e Redis ativos).
- **Executar notification-service local:** mvn -pl services/notification-service spring-boot:run (porta 8084; espera PostgreSQL e Kafka ativos).
- **Frontend (React + TS):** cd frontend && npm install && npm run dev (porta 5173; configure VITE_API_BASE_URL=http://localhost:8080).
- **Imagens Docker:** docker compose build api-service gateway-service integration-service processing-service notification-service e docker compose up -d sobem a pilha.
- **Rotas publicadas pela borda:** /api/v1/sources, /api/v1/integrations (CRUD/status; POST /{id}/sync), POST /api/v1/events (ingestão 202), /api/v1/events/{eventId}, /api/v1/inconsistencies, /api/v1/dlq (+replay), /api/v1/batches (CSV/JSON), /api/v1/notifications, /api/v1/notification-channels, /api/v1/dashboards/overview, /api/v1/audit-logs (ADMIN).

Guia completo: [docs/07-instalacao-local.md](docs/07-instalacao-local.md).

---

## ☸️ Kubernetes (Fase 6)

Manifests em infra/k8s/base (Kustomize), validados com kubectl kustomize. Guia completo (kind/k3d, build/load de imagens, apply, port-forward): [infra/k8s/README.md](infra/k8s/README.md).

---

## ☁️ Azure & Hardening (Fase 7)

- Blueprint de deploy: [docs/08-deploy-azure-hardening.md](docs/08-deploy-azure-hardening.md) (AKS/ACR/Key Vault/PostgreSQL/Redis/Observabilidade) + IaC base em infra/azure/ (Bicep).
- Overlay K8s Azure: infra/k8s/overlays/azure (imagens ACR/tag, config gerenciada, ingress).
- CD manual: .github/workflows/cd-azure.yml (build/push ACR + deploy AKS via OIDC).
- Carga (k6): load-tests/k6/ingest-and-query.js (guia em load-tests/README.md).
- Checklist segurança/benchmark: [docs/09-checklist-seguranca-carga.md](docs/09-checklist-seguranca-carga.md).

---

## 📄 Licença

MIT — veja [LICENSE](LICENSE).
