# api-service

**Fase 2 — implementado.** Serviço de administração e leitura do FlowStream (porta `8081`, Spring Boot 3.4 / Java 21, servlet stack).

Responsabilidades implementadas:

- **Segurança OAuth2 Resource Server (JWT)**: `FlowStreamJwtDecoder` valida assinatura HMAC com `JWT_SECRET` e expiração; API 100% stateless.
- **RBAC** via `@PreAuthorize` com papéis `ADMIN`, `INTEGRATION_MANAGER`, `OPERATOR`, `VIEWER` (`JwtRolesConverter` aceita claim `roles` e o formato Keycloak `realm_access.roles`).
- **Multi-tenant**: `organization_id` do token define o tenant; **toda** consulta e toda criação são escopadas por organização — fonte de outra org resulta em 404 (sem vazamento de existência).
- **Domínios**: fontes de dados (`/api/v1/sources`), integrações (`/api/v1/integrations`, `PATCH /{id}/status`), KPIs (`/api/v1/dashboards/overview`) e trilha de auditoria (`/api/v1/audit-logs`, apenas ADMIN).
- **Auditoria append-only**: `AuditService` registra ator/tenant/entidade/detalhes em mutações (`api.audit_logs`); sem operações de update/delete no repositório.
- **Persistência**: JPA + PostgreSQL 17 com Flyway (`api.sources`, `api.integrations`, `api.audit_logs`; unique `(organization_id, name)` para fontes).
- **Erros RFC 7807** (`ProblemDetail`) para validação (400), não encontrado (409/404), acesso negado (403) e erro interno (500).
- **Validação de entrada** com Bean Validation em todos os DTOs.

Testes (`mvn -pl services/api-service verify`): MockMvc cobrindo 401 sem token, 403 de VIEWER em criação, 201 + auditoria para INTEGRATION_MANAGER, 409 de nome duplicado no tenant, isolamento multi-tenant em listagens/auditoria/dashboard, 400 com payload inválido; unitários (Mockito) para serviços de fontes/integrações e mapeamento de papéis JWT.
