# Frontend — FlowStream Panel

Painel de monitoramento e administração (React + TypeScript + Vite).

## Rodar localmente
`ash
npm install
npm run dev
`
App em http://localhost:5173. Configure a API via VITE_API_BASE_URL (default http://localhost:8080).

## Fluxos implementados (Fase 5)
- Login por JWT (cole o token; claims sub, organization_id, 
oles).
- Dashboard (visão geral via /api/v1/dashboards/overview).
- Cadastro/listagem de fontes e integrações.
- Importação de lote CSV/JSON e visualização do resultado.
- Inspeção de DLQ/inconsistências e replay de DLQ.
- Listagem de notificações.

## Testes E2E (Playwright)
`ash
npm run test:e2e
`
Smoke test cobre login e navegação pelos fluxos principais.
