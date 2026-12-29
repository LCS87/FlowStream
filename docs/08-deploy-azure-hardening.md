# 08 - Deploy Azure & Hardening (Fase 7)

> Objetivo: blueprint **reproduzível** para rodar o FlowStream em Azure com postura de segurança reforçada. Este documento descreve o alvo de nuvem e os passos operacionais; a execução real depende de uma subscription Azure e de credenciais do ambiente.

## Arquitetura alvo (Azure)

| Componente | Escolha recomendada | Observação |
| --- | --- | --- |
| Compute | **AKS** (Azure Kubernetes Service) | Reusa manifests de `infra/k8s/base` + overlay `infra/k8s/overlays/azure` |
| Imagens | **ACR** (Azure Container Registry) | Build/push pelo workflow `.github/workflows/cd-azure.yml` |
| Segredos | **Azure Key Vault** + CSI Secrets Store Driver | Segredos não ficam em manifesto; sincronizados como Secret K8s |
| Banco relacional | **Azure Database for PostgreSQL Flexible Server** | Substitui Postgres do compose em prod |
| Cache / rate-limit / idempotência | **Azure Cache for Redis** | Usado pelo gateway (rate limit) e processing (idempotência) |
| Mensageria | **Azure Event Hubs (Kafka API)** *ou* Kafka gerenciado (Confluent/AKS) | Mantém protocolo Kafka; ajustar `bootstrap.servers`/SASL |
| Observabilidade | **Azure Monitor / Application Insights + Log Analytics** | OTLP/agent; métricas Prometheus via Managed Prometheus/Grafana (opcional) |
| Ingress/TLS | NGINX Ingress + cert-manager (Let's Encrypt) ou App Gateway | TLS obrigatório; CORS restrito |
| Identidade | Microsoft Entra ID (OIDC/JWT) | `JWT_ISSUER_URI` + JWKS; `JWT_SECRET` apenas para dev local |

## Pré-requisitos

- Azure CLI (`az`) autenticado (`az login`)
- `kubectl`, `helm` (opcional), `kustomize` (ou `kubectl kustomize`)
- Permissões: Contributor na subscription/resource group + permissão para ACR/AKS/Key Vault
- GitHub Actions secrets configurados (para CD): `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID` (OIDC/federated) ou service principal; `ACR_NAME`, `AKS_RESOURCE_GROUP`, `AKS_CLUSTER_NAME`

## 1) Provisionar infraestrutura (Bicep - blueprint)

Arquivos: `infra/azure/main.bicep` e `infra/azure/parameters.dev.json`.

```bash
# Variáveis
RG=rg-flowstream-dev
LOC=brazilsouth
az group create -n $RG -l $LOC

# Deploy (ajuste parâmetros antes)
az deployment group create \
  -g $RG \
  -f infra/azure/main.bicep \
  -p infra/azure/parameters.dev.json
```

> O Bicep é um **ponto de partida** (nomenclatura/SKUs devem ser revisados para custo/segurança da sua subscription). Em ambientes regulados, aplique private endpoints, VNet integration e políticas.

## 2) Build e push das imagens (ACR)

```bash
ACR=<seu_acr>
az acr login -n $ACR
TAG=$(git rev-parse --short HEAD)

docker build -f services/gateway-service/Dockerfile -t $ACR.azurecr.io/flowstream/gateway-service:$TAG .
docker build -f services/api-service/Dockerfile -t $ACR.azurecr.io/flowstream/api-service:$TAG .
docker build -f services/integration-service/Dockerfile -t $ACR.azurecr.io/flowstream/integration-service:$TAG .
docker build -f services/processing-service/Dockerfile -t $ACR.azurecr.io/flowstream/processing-service:$TAG .
docker build -f services/notification-service/Dockerfile -t $ACR.azurecr.io/flowstream/notification-service:$TAG .
docker build -f frontend/Dockerfile -t $ACR.azurecr.io/flowstream/frontend:$TAG ./frontend

docker push $ACR.azurecr.io/flowstream/gateway-service:$TAG
docker push $ACR.azurecr.io/flowstream/api-service:$TAG
docker push $ACR.azurecr.io/flowstream/integration-service:$TAG
docker push $ACR.azurecr.io/flowstream/processing-service:$TAG
docker push $ACR.azurecr.io/flowstream/notification-service:$TAG
docker push $ACR.azurecr.io/flowstream/frontend:$TAG
```

## 3) Conectar ao AKS e aplicar overlay

```bash
az aks get-credentials -g $RG -n <aks_name> --overwrite-existing

# Ajuste imagens/hosts no overlay antes de aplicar
kubectl apply -k infra/k8s/overlays/azure

kubectl -n flowstream rollout status deploy/gateway-service
kubectl -n flowstream get pods
```

## 4) Segredos (Key Vault)

- Armazene: `POSTGRES_PASSWORD`, `JWT_SECRET` (ou use apenas issuer/JWKS), `REDIS_PASSWORD`, connection strings conforme necessário.
- Instale CSI Secrets Store Driver + provider Azure no AKS e crie `SecretProviderClass` mapeando para o Secret `flowstream-secrets` (ver comentário no overlay).
- **Nunca** commitar segredos reais; `.env` permanece local.

## 5) Observabilidade (cloud)

- Habilitar Container Insights / Managed Prometheus no AKS (ou coletor OTel -> Azure Monitor).
- Configurar `OTEL_EXPORTER_OTLP_ENDPOINT` para o collector/endpoint do ambiente.
- Dashboards mínimos: ingestão x processado, DLQ, latência p95, consumer lag, taxa 429/5xx.
- Alertas: DLQ > 0 por janela, falha de relay outbox, readiness failing, erro 5xx sustentado.

## 6) Hardening aplicado no repo (Fase 7)

- Gateway: CORS por allowlist (`CORS_ALLOWED_ORIGINS`), rate limit Redis, JWT na borda, headers de segurança (default filters), correlação `X-Correlation-Id`.
- Serviços: OAuth2 Resource Server/JWT, RBAC, multi-tenant por `organization_id`, Bean Validation, queries parametrizadas (Spring Data), actuator limitado a `health,info,prometheus` + probes.
- K8s: `runAsNonRoot`/`allowPrivilegeEscalation: false`/drop capabilities no overlay Azure, requests/limits, probes.
- CI: build+test + relatórios; CD separado (manual) para Azure.
- Supply chain (recomendado): Dependabot/Trivy, pin de imagens por digest em produção.

## 7) Checklist de liberação

Ver `docs/09-checklist-seguranca-carga.md`. Só promover para produção quando o checklist crítico estiver OK e o teste de carga atender o SLO definido.