# 07 — Instalação e Execução Local

## Pré-requisitos

- **Git** >= 2.40
- **Docker Desktop** (ou Docker Engine) + Docker Compose v2
- **Java 21** (Temurin/OpenJDK) — para rodar os serviços nas fases 2+
- **Node.js 22+** e npm/pnpm — para o frontend (fase 5)
- (Opcional) **Maven 3.9+** — se não usar o wrapper `mvnw` que será adicionado nos serviços

Verificação rápida (PowerShell):

```powershell
git --version
docker --version
docker compose version
java -version
node --version
```

## 1. Clonar o repositório

```powershell
git clone <URL_DO_REPOSITORIO>
cd FlowStream
```

## 2. Configurar variáveis de ambiente

```powershell
Copy-Item .env.example .env
# Edite .env e troque segredos (POSTGRES_PASSWORD, JWT_SECRET, etc.)
```

> Nunca versione o arquivo `.env` (já está no `.gitignore`).

## 3. Subir a infraestrutura local (Fase 1)

O `docker-compose.yml` na raiz sobe as dependências de infraestrutura:

- PostgreSQL 17 (`localhost:5432`)
- MongoDB 8 (`localhost:27017`)
- Redis 7 (`localhost:6379`)
- Apache Kafka em modo KRaft (`localhost:9092`)
- OpenTelemetry Collector (`4317` gRPC / `4318` HTTP)
- Prometheus (`http://localhost:9090`)
- Grafana (`http://localhost:3000`, padrão `admin/admin`)

```powershell
docker compose up -d
docker compose ps
```

Para acompanhar logs:

```powershell
docker compose logs -f kafka postgres
```

Para parar:

```powershell
docker compose down
```

Para parar e **apagar volumes** (reset total dos dados locais):

```powershell
docker compose down -v
```

## 4. Verificações de saúde

- Prometheus targets: http://localhost:9090/targets
- Grafana: http://localhost:3000
- Kafka (listar tópicos, dentro do container):

```powershell
docker exec -it flowstream-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

## 5. Microsserviços e frontend (fases seguintes)

Os serviços Spring Boot e o frontend React serão adicionados nas fases 2–5 do roadmap.
Quando disponíveis, o fluxo típico será:

```powershell
# Exemplo (por serviço, quando o Maven wrapper existir)
cd services/api-service
./mvnw spring-boot:run
```

Portas planejadas:
- Gateway: `8080`
- API Service: `8081`
- Integration Service: `8082`
- Processing Service: `8083`
- Notification Service: `8084`
- Frontend (Vite): `5173`

## 6. Testes (quando os módulos existirem)

```powershell
# Unitários + integração (por serviço)
./mvnw verify

# E2E (frontend)
cd frontend
npm run test:e2e
```

## 7. Troubleshooting

- **Porta em uso:** altere o mapeamento no `docker-compose.yml` ou pare o processo conflitante.
- **Kafka não sobe:** confirme Docker com memória suficiente (>= 4 GB recomendado) e remova volume antigo (`docker compose down -v`).
- **`host.docker.internal` no Linux:** substitua por o IP do host ou use a rede do compose; no Docker Desktop (Windows/Mac) funciona por padrão.
- **Segredos:** não commite `.env`; use `.env.example` como referência.