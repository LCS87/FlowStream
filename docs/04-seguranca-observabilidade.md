# 04 — Segurança e Observabilidade

## Segurança

| Controle | Estratégia |
| --- | --- |
| **Autenticação** | Spring Security + **OAuth2 Resource Server (JWT)**; compatível com provedor OIDC (ex.: Keycloak local / Microsoft Entra ID na Azure) |
| **Autorização (RBAC)** | `@EnableMethodSecurity` com papéis: `ADMIN`, `INTEGRATION_MANAGER`, `OPERATOR`, `VIEWER` |
| **Multi-tenancy** | `organizationId` extraído da claim do JWT (nunca confiado apenas ao body/query) e aplicado em todas as consultas JPA e MongoDB |
| **Validação de entrada** | Bean Validation (`jakarta.validation`) em todos os DTOs + validação de schema do payload |
| **SQL Injection** | Queries exclusivamente via Spring Data JPA/parameter binding — zero concatenação de SQL |
| **CORS** | Lista explícita via `CORS_ALLOWED_ORIGINS` configurada no Gateway |
| **Rate Limiting** | `RequestRateLimiter` do Spring Cloud Gateway respaldado por Redis (por organização/IP) |
| **Gestão de segredos** | Somente variáveis de ambiente (`.env` ignorado no Git); Azure Key Vault em produção |
| **Auditoria** | Tabela append-only `audit_logs` registrando `actor`, `organizationId`, `action`, `resource`, `before/after` sanitizados, `correlationId` e timestamp |

### Matriz RBAC (Resumo)

| Ação | ADMIN | INTEGRATION_MANAGER | OPERATOR | VIEWER |
| --- | :---: | :---: | :---: | :---: |
| Consultar dashboards / métricas | ✅ | ✅ | ✅ | ✅ |
| Consultar inconsistências / DLQ | ✅ | ✅ | ✅ | ✅ |
| Reprocessar DLQ / disparar sync | ✅ | ✅ | ✅ | — |
| Importar lotes CSV/JSON | ✅ | ✅ | ✅ | — |
| Criar/editar fontes e integrações | ✅ | ✅ | — | — |
| Gerenciar usuários e ver auditoria | ✅ | — | — | — |

## Observabilidade Distribuída

### Os 3 Pilares

1. **Logs estruturados (JSON)**
   - Campos padrão: `timestamp`, `level`, `service`, `traceId`, `spanId`, `correlationId`, `organizationId`, `eventId`, `message`.
   - Sanitização obrigatória (nunca logar tokens, senhas ou PII sensível).

2. **Métricas (Micrometer → Prometheus → Grafana)**
   - Métricas de aplicação e JVM padrão via Actuator (`/actuator/prometheus`).
   - Métricas customizadas de negócio:
     - `flowstream_events_ingested_total{source, org}`
     - `flowstream_events_processed_total{event_type, status}`
     - `flowstream_events_duplicate_total{source}`
     - `flowstream_events_dlq_total{reason}`
     - `flowstream_event_processing_duration_seconds` (histograma p50/p95/p99)
     - `flowstream_outbox_pending_count`
     - `flowstream_kafka_consumer_lag`

3. **Tracing distribuído (OpenTelemetry)**
   - Propagação W3C `traceparent` entre `frontend → gateway → services → Kafka → consumers`.
   - Exportação via OTLP (`OTEL_EXPORTER_OTLP_ENDPOINT`) para collector local (Tempo/Jaeger) e Azure Monitor/Application Insights em nuvem.

### Health Checks

Todos os serviços expõem:
- `/actuator/health/liveness` — processo vivo
- `/actuator/health/readiness` — pronto para receber tráfego (verifica dependências críticas)
