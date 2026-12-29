# Azure (blueprint)

Ponto de partida para provisionar o baseline da Fase 7 via Bicep.

## Recursos
- Log Analytics (Container Insights)
- ACR
- Key Vault (RBAC)
- Azure Database for PostgreSQL Flexible Server (db `flowstream`)
- Azure Cache for Redis (TLS)
- AKS (system pool) + role assignment AcrPull

## Deploy
```bash
az group create -n rg-flowstream-dev -l brazilsouth
az deployment group create -g rg-flowstream-dev -f infra/azure/main.bicep -p infra/azure/parameters.dev.json
```

## Observações
- Ajuste nomes (globais/únicos), SKUs e rede (private endpoints/VNet) para produção.
- Mensageria Kafka gerenciada (Event Hubs Kafka API ou Confluent) não incluída no Bicep base — provisionar conforme padrão do time e configurar `KAFKA_BOOTSTRAP_SERVERS`/SASL.
- Armazene segredos no Key Vault e sincronize via CSI Secrets Store Driver (ver overlay k8s).