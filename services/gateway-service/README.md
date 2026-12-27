# gateway-service

**Fase 2 — implementado.** Borda única de entrada do FlowStream (porta `8080`, Spring Cloud Gateway reativo).

Responsabilidades implementadas:

- **Autenticação JWT na borda** (`ReactiveFlowStreamJwtDecoder`): valida assinatura HMAC (HS256/384/512) com `JWT_SECRET` e rejeita tokens expirados/inválidos antes de rotear; health probes do Actuator permanecem públicos.
- **Roteamento por serviço** (`application.yml`): `/api/v1/sources|integrations|dashboards|audit-logs` → api-service; rotas já declaradas para `integration` (ingestão `POST /api/v1/events` e `/integrations/{id}/sync`), `processing` (batches, eventos, inconsistências, DLQ) e `notification`, que serão ligadas nas Fases 3–5.
- **Correlation id** (`CorrelationIdFilter`, `X-Correlation-Id`): gera quando ausente, propaga ao destino e devolve ao cliente.
- **Rate limit distribuído** com Redis (`RequestRateLimiter` + Redis Rate Limiter) nas rotas do api-service.
- **Observabilidade**: Actuator health liveness/readiness + endpoint Prometheus.

Testes: decodificação/rejeição de tokens (válido, segredo divergente, expirado) e propagação/geração de correlation-id (`mvn -pl services/gateway-service verify`).
