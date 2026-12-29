# 09 - Checklist de Segurança e Teste de Carga (Fase 7)

## A) Checklist de Segurança (pré-produção)

### Identidade e acesso
- [ ] JWT validado por issuer/JWKS (Entra ID) em prod; `JWT_SECRET` de dev desativado
- [ ] RBAC revisado (ADMIN / INTEGRATION_MANAGER / OPERATOR / VIEWER) nos endpoints sensíveis
- [ ] `organization_id` obrigatório no token; consultas sempre filtradas por tenant
- [ ] Auditoria append-only para ações administrativas e replay de DLQ

### Rede e borda
- [ ] TLS obrigatório (Ingress/App Gateway); HTTP redireciona para HTTPS
- [ ] CORS allowlist explícita (`CORS_ALLOWED_ORIGINS`) — sem `*` com credenciais
- [ ] Rate limiting ativo (Redis) e testado (429 sob rajada)
- [ ] Headers de segurança: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` (ou CSP frame-ancestors), `Referrer-Policy`, HSTS no edge

### Dados e segredos
- [ ] Segredos no Key Vault / Secrets do cluster; nenhum segredo no git (`.env` ignorado)
- [ ] Credenciais de DB/Redis/Kafka com menor privilégio e rotação definida
- [ ] Backups/restore testados (PostgreSQL) e política de retenção definida
- [ ] Logs sem PII/segredos (tokens, senhas, payload sensível mascarado)

### Aplicação
- [ ] Bean Validation em DTOs; payloads inválidos retornam 400 (ProblemDetail)
- [ ] Sem SQL concatenado (Spring Data/parametrizado)
- [ ] Actuator: apenas `health,info,prometheus`; probes habilitados; sem env/configprops expostos publicamente
- [ ] Dependências/containers escaneados (Trivy/Dependabot); imagens por digest em prod

### Mensageria e processamento
- [ ] Idempotência validada (reenvio não duplica efeito)
- [ ] Retry/DLQ/replay validados; replay auditado
- [ ] Consumer lag monitorado; alertas para DLQ > 0

## B) Teste de Carga (k6) — execução

Script: `load-tests/k6/ingest-and-query.js`.

```bash
# Exemplo (local/staging)
k6 run -e BASE_URL=http://localhost:8080 -e TOKEN=<jwt> load-tests/k6/ingest-and-query.js
```

Parâmetros sugeridos (ajustar ao SLO):
- Carga leve: 10 VUs, 2 min
- Carga média: 50 VUs, 5 min
- Rajada: 100 VUs, 1 min (validar 429/rate-limit)

## C) Relatório de benchmark (template)

Preencha após execução em ambiente controlado (staging).

| Item | Valor |
| --- | --- |
| Data / ambiente |  |
| Versão (commit/tag) |  |
| Infra (nós/CPU/mem/DB/Redis/Kafka) |  |
| Cenário | ingestão + consulta (mix) |
| VUs / duração |  |
| RPS sustentado |  |
| Latência p50 / p95 / p99 (ingest) |  |
| Latência p50 / p95 / p99 (query) |  |
| Taxa de erro (HTTP 5xx / falhas) |  |
| 429 (rate limit) observado |  |
| Consumer lag máx. |  |
| DLQ gerada |  |
| CPU/mem (serviços) |  |
| Gargalos identificados |  |
| Ações tomadas / próximas |  |

### SLOs sugeridos (iniciais)
- Disponibilidade API: 99.9% (mensal)
- Ingestão (`POST /events`) p95 < 300ms (ack 202)
- Consultas p95 < 500ms
- Erro 5xx < 1% em carga nominal
- Nenhuma perda de evento aceito (outbox + DLQ para falhas)