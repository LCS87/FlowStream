# Kubernetes (Fase 6)

Manifests base em `infra/k8s/base` (Kustomize) para rodar o FlowStream em cluster local (`kind` ou `k3d`).

## Pré-requisitos
- Docker
- kubectl
- kind (ou k3d)
- Imagens locais dos serviços (build)

## 1) Criar cluster (kind)
```bash
kind create cluster --name flowstream --config infra/k8s/kind-config.yaml
```

## 2) Build das imagens
Na raiz do repo:
```bash
docker build -f services/gateway-service/Dockerfile -t flowstream/gateway-service:local .
docker build -f services/api-service/Dockerfile -t flowstream/api-service:local .
docker build -f services/integration-service/Dockerfile -t flowstream/integration-service:local .
docker build -f services/processing-service/Dockerfile -t flowstream/processing-service:local .
docker build -f services/notification-service/Dockerfile -t flowstream/notification-service:local .
docker build -f frontend/Dockerfile -t flowstream/frontend:local ./frontend
```

## 3) Carregar imagens no kind
```bash
kind load docker-image flowstream/gateway-service:local --name flowstream
kind load docker-image flowstream/api-service:local --name flowstream
kind load docker-image flowstream/integration-service:local --name flowstream
kind load docker-image flowstream/processing-service:local --name flowstream
kind load docker-image flowstream/notification-service:local --name flowstream
kind load docker-image flowstream/frontend:local --name flowstream
```

> Para **k3d**: `k3d image import <imagem> -c <cluster>`.

## 4) Aplicar manifests
```bash
kubectl apply -k infra/k8s/base
kubectl -n flowstream get pods
```

## 5) Acesso
- Gateway (API): http://localhost:8080 (NodePort 30080 mapeado pelo kind-config)
- Frontend: http://localhost:5173 (NodePort 30081)

Alternativa (port-forward):
```bash
kubectl -n flowstream port-forward svc/gateway-service 8080:8080
kubectl -n flowstream port-forward svc/frontend 5173:80
```

## Observações
- `Secret` contém valores de dev (trocar em ambientes reais; na Fase 7 usar Key Vault/External Secrets).
- Postgres/Kafka/Redis/Mongo sobem como dependências single-node (dev/local).
- HPAs exigem `metrics-server` instalado no cluster.
- Probes: `/actuator/health/liveness` e `/actuator/health/readiness`.
