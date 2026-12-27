# 06 — Roadmap de Execução

Estratégia incremental: **fazer o primeiro evento fluir de ponta a ponta antes de adicionar complexidade de nuvem**.

| Fase | Nome | Entregáveis principais | Critério de pronto (DoD) |
| --- | --- | --- | --- |
| **0** | **Fundação e Planejamento** *(atual)* | Estrutura monorepo, docs, contratos, ADRs, `.gitignore`, `.env.example`, templates GitHub | Planejamento revisado e repositório público criado |
| **1** | **Infra Local & Observabilidade Base** | `docker-compose.yml` (Postgres 17, Mongo 8, Redis 7, Kafka KRaft, Prometheus, Grafana, OTel Collector) + CI inicial GitHub Actions + SonarQube | `docker compose up` saudável e dashboards base acessíveis |
| **2** | **Gateway + API Service + Segurança** | `gateway-service` (CORS, Redis Rate Limit, `X-Correlation-Id`), `api-service` (JWT/OAuth2, RBAC, org multi-tenancy, fontes, integrações, auditoria, Flyway) | Testes MockMvc de auth/RBAC/multi-tenant verdes |
| **3** | **Ingestão + Outbox + Kafka** | `integration-service` (`POST /api/v1/events`, Outbox transacional + relay, conector externo com Resilience4j Circuit Breaker) | Evento aceito (`202`) chega ao Kafka com Testcontainers |
| **4** | **Processamento, Idempotência, DLQ & Batch** | `processing-service` (consumers Kafka, idempotência Redis + Postgres, MongoDB, retry topics, DLQ + replay, **Spring Batch** CSV/JSON) | Reenvio não duplica; erro cai em DLQ e replay funciona |
| **5** | **Notificações & Frontend React/TS** | `notification-service` (alertas/webhooks) + painel React/TS (dashboards, integrações, lotes, inconsistências, DLQ, auditoria) + **Playwright E2E** | Fluxo completo pela UI validado ponta a ponta |
| **6** | **Kubernetes (K8s)** | Dockerfiles multi-stage otimizados, manifests/Helm (`Deployment`, `Service`, `ConfigMap`, `Secret`, `HPA`, probes) | Stack sobe em cluster local (`kind`/`k3d`) |
| **7** | **Cloud (Azure) & Hardening** | Blueprint AKS, Azure Key Vault, serviços gerenciados/observabilidade, revisão de segurança e testes de carga | Documentação de deploy reproduzível e relatório de benchmark |

## Como usar branches e PRs

- `main` sempre verde e protegida.
- Branches por fase/feature: `feat/f1-docker-compose`, `feat/f3-outbox-relay`, `fix/...`.
- Todo PR inclui testes automatizados, descrição clara e vínculo com a fase do roadmap.
