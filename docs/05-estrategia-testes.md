# 05 — Estratégia de Testes

## Pirâmide e Metas

| Camada | Ferramentas | Meta |
| --- | --- | --- |
| **Unitários** | JUnit 5, Mockito, AssertJ | **>= 70%** de cobertura nos módulos de domínio e aplicação |
| **Web / Segurança** | MockMvc, Spring Security Test | Autenticação, RBAC, isolamento entre organizações e validação de entrada |
| **Integração** | Spring Boot Test + **Testcontainers** | PostgreSQL, MongoDB, Redis e Kafka reais cobrindo fluxos críticos |
| **End-to-End (E2E)** | **Playwright** | Fluxos principais do usuário no painel React |
| **Análise estática** | SonarQube / SpotBugs / ESLint | Quality Gate ativo no CI (zero bugs críticos/vulnerabilidades) |

## Fluxos Críticos Obrigatórios em Integração

1. **Ingestão + Outbox:** `POST /api/v1/events` grava evento e `outbox_events` na mesma transação; falha simulada não deixa estado inconsistente.
2. **Relay Outbox → Kafka:** registro `PENDING` é publicado em `flowstream.events.raw` e marcado como `SENT` com headers de tracing.
3. **Idempotência:** publicar o mesmo evento duas vezes resulta em **apenas 1** documento em `processed_events` e incrementa métrica de duplicidade.
4. **Retry & DLQ:** erro transitório percorre tópicos de retry; erro permanente ou esgotado cai na DLQ e dispara alerta no `notification-service`.
5. **Replay de DLQ:** acionar reprocessamento reenvia a mensagem e grava entrada em `audit_logs`.
6. **Spring Batch (CSV/JSON):** lote misto (linhas válidas e inválidas) persiste válidas e registra inconsistências com motivo.
7. **Circuit Breaker:** conector externo com falhas consecutivas abre o circuito (Resilience4j) e altera status para `DEGRADED`.
8. **Isolamento Multi-tenant:** usuário da `org_A` recebe `403`/`404` ao tentar ler ou reprocessar recursos da `org_B`.

## Fluxos E2E (Playwright)

1. Login e exibição do shell conforme papel RBAC.
2. Cadastro de fonte de dados e integração.
3. Upload de arquivo CSV/JSON e acompanhamento do status do lote.
4. Visualização de dashboard com volume/falhas.
5. Inspeção de item na DLQ e execução de reprocessamento.

## Execução no CI

- PRs rodam build, testes unitários + cobertura (`JaCoCo`), análise estática e testes de integração quando aplicável.
- Merge em `main` executa pipeline completo incluindo build de imagens Docker e smoke/E2E.
