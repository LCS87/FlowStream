# Load Tests (k6)

Script base: `k6/ingest-and-query.js` (ingestão `POST /api/v1/events` + consulta `GET /api/v1/dashboards/overview`).

## Requisitos
- [k6](https://k6.io/docs/get-started/installation/)
- Token JWT válido (claims `sub`, `organization_id`, `roles`) e `sourceId` existente para a org.

## Execução
```bash
k6 run \
  -e BASE_URL=http://localhost:8080 \
  -e TOKEN="<jwt>" \
  -e SOURCE_ID="<sourceId>" \
  -e ORG_ID="<organizationId>" \
  load-tests/k6/ingest-and-query.js
```

## Notas
- O script usa `Idempotency-Key` única por iteração (simula clientes corretos). Para testar dedupe, fixe a mesma chave.
- Ajuste `stages/thresholds` conforme o SLO do ambiente (ver `docs/09-checklist-seguranca-carga.md`).
- Rode contra staging (não produção) sem autorização/isolamento.