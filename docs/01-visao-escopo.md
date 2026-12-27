# 01 — Visão e Escopo

## Problema

Empresas que integram múltiplos sistemas (ERPs, CRMs, APIs externas, planilhas e webhooks) enfrentam problemas recorrentes:

- Eventos duplicados ou perdidos durante indisponibilidades.
- Falta de visibilidade sobre inconsistências de dados e falhas silenciosas.
- Acoplamento forte entre sistemas produtores e consumidores.
- Reprocessamento manual, arriscado e sem trilha de auditoria.

## Solução

O **FlowStream** é uma plataforma multi-tenant de **integração e processamento de eventos e lotes**, orientada a eventos (Kafka), com garantia de entrega confiável (Outbox + idempotência), tratamento estruturado de falhas (retry + DLQ), detecção de inconsistências e painel operacional em tempo real.

## Objetivos de Engenharia

1. Demonstrar **sistemas distribuídos na prática** (Kafka, Outbox, Idempotência, DLQ, Circuit Breaker, Consistência Eventual, Consumer Groups).
2. Trabalhar com **persistência poliglota justificada** (PostgreSQL, MongoDB, Redis).
3. Aplicar **engenharia de qualidade de produção** (Testcontainers, Playwright, CI/CD, SonarQube, OpenTelemetry, Prometheus/Grafana).
4. Manter escopo realista e incremental, entregando valor verificável em cada fase.

## Personas

| Persona | Papel RBAC | Necessidade principal |
| --- | --- | --- |
| **Administrador da Organização** | `ADMIN` | Gerenciar usuários, papéis, limites e trilha de auditoria |
| **Gestor de Integrações** | `INTEGRATION_MANAGER` | Cadastrar fontes, configurar conectores e regras de validação |
| **Operador** | `OPERATOR` | Monitorar execuções, investigar inconsistências e reprocessar DLQ |
| **Visualizador** | `VIEWER` | Consultar dashboards, métricas e histórico em modo leitura |

## Requisitos Funcionais

### 1. Gerenciamento de integrações
- Cadastro de fontes de dados por organização (REST, API externa, CSV/JSON).
- Configuração de integrações (endpoint, autenticação, schema esperado, política de retry).
- Consumo de APIs externas com Circuit Breaker e Retry (Resilience4j).
- Monitoramento de saúde e status de cada integração (`ACTIVE`, `DEGRADED`, `PAUSED`, `ERROR`).

### 2. Processamento de eventos
- Recebimento de eventos via REST (`POST /api/v1/events`).
- Gravação transacional com **Outbox Pattern** e publicação assíncrona no Kafka.
- Validação de schema, regras de negócio e transformação para modelo canônico.
- Controle de duplicidade (idempotência por `organizationId + idempotencyKey`).
- Retry escalonado e encaminhamento para Dead Letter Queue (DLQ).
- Reprocessamento manual ou seletivo de mensagens da DLQ com auditoria.

### 3. Processamento em lote
- Upload e importação de arquivos **CSV e JSON** via **Spring Batch**.
- Processamento em chunks com skip/retry configuráveis.
- Identificação e classificação de registros inconsistentes.
- Persistência dos resultados e relatório por execução.

### 4. Monitoramento e notificações
- Volume de eventos processados, falhas, inconsistências e DLQ.
- Tempo médio de processamento, latência (p95/p99) e throughput.
- Status de saúde dos microsserviços e consumer lag.
- Histórico de execuções e alertas (in-app / webhook) em falhas críticas.

## Requisitos Não Funcionais

- **Confiabilidade:** nenhuma perda silenciosa de eventos aceitos (`202 Accepted` somente após persistência durável no PostgreSQL/Outbox).
- **Idempotência:** reenvio da mesma `idempotencyKey` não duplica efeitos colaterais.
- **Isolamento:** multi-tenancy rigoroso por `organizationId` em todas as camadas.
- **Segurança:** OAuth2 Resource Server / JWT, RBAC, rate limiting, Bean Validation, auditoria append-only.
- **Observabilidade:** `traceId`/`correlationId` propagado em REST + Kafka; métricas Prometheus; health checks Actuator.
- **Testabilidade:** cobertura unitária >= 70% em domínio/aplicação; Testcontainers nos fluxos críticos.

## Dentro do MVP vs. Fora do MVP

| Dentro do MVP (Fases 0–5) | Evolução posterior (Fases 6–7) |
| --- | --- |
| 5 microsserviços + React/TS + Docker Compose | Kubernetes (Helm/manifests) |
| Kafka KRaft + Outbox + Idempotência + Retry/DLQ | Deploy Azure (AKS, Key Vault, serviços gerenciados) |
| Spring Batch (CSV/JSON) + inconsistências | Conectores de mercado (ERP/CRM reais) |
| JWT/RBAC + Multi-tenancy + Rate Limit + Auditoria | Motor visual de regras/transformações no frontend |
| OpenTelemetry + Prometheus + Grafana + CI/CD | Billing SaaS / auto-scaling por lag (KEDA) |
