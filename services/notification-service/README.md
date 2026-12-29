# notification-service

Serviço de notificações do FlowStream (Fase 5).

**Responsabilidades:** consome lowstream.events.dlq e lowstream.alerts, deduplica por (organization_id,dedupe_key), persiste notificações e faz dispatch de webhooks ativos por organização.

- Porta local: 8084
- Dono dos dados: PostgreSQL (schema 
otification)

## Endpoints
- GET /api/v1/notifications — lista notificações da organização (paginado)
- POST /api/v1/notification-channels — cadastra canal webhook (ADMIN/INTEGRATION_MANAGER)
- GET /api/v1/notification-channels — lista canais

## Execução
`ash
mvn -pl services/notification-service spring-boot:run
`
Requer PostgreSQL, Kafka e JWT_SECRET.
