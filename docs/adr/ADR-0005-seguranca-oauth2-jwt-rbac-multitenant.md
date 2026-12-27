# ADR-0005 — OAuth2 Resource Server (JWT), RBAC e Multi-tenancy

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
Como plataforma de integração multi-organização, vazamento de dados entre clientes ou acesso indevido a ações sensíveis (ex.: replay de DLQ, criação de integrações) é inaceitável.

## Decisão
- Todos os serviços atuam como **OAuth2 Resource Server (JWT)** validando assinatura, expiração, `roles` e `organizationId`.
- **RBAC** com 4 papéis (`ADMIN`, `INTEGRATION_MANAGER`, `OPERATOR`, `VIEWER`).
- **`organizationId` derivado da claim do JWT** e aplicado em todas as consultas e publicações de eventos.

## Consequências
- **Positivas:** compatível com Keycloak local e Microsoft Entra ID na Azure; segurança testável via MockMvc/Testcontainers.
- **Negativas:** requer atenção para propagar contexto de segurança também em jobs assíncronos e replays.
