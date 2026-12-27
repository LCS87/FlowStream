# notification-service

Serviço de notificações do FlowStream.

**Responsabilidades (planejado):** consumo de eventos de falha/DLQ/alertas, disparo de webhooks/notificações, deduplicação.

- Porta local: `8084`
- Dono dos dados: PostgreSQL (schema `notification`), Redis
- Fase: 5 (ver [../../docs/06-roadmap.md](../../docs/06-roadmap.md))