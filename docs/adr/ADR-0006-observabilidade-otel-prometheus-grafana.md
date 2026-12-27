# ADR-0006 — Observabilidade com OpenTelemetry, Prometheus e Grafana

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
Em um sistema assíncrono com 5 serviços e Kafka, depurar falhas sem correlação de traces, métricas e logs estruturados é inviável.

## Decisão
- **OpenTelemetry** com propagação W3C `traceparent` em REST e headers Kafka.
- **Micrometer + Prometheus + Grafana** para métricas JVM, latência, throughput, duplicidades, outbox pendente, DLQ e consumer lag.
- **Logs JSON estruturados** contendo `traceId`, `spanId`, `correlationId` e `organizationId`.

## Consequências
- **Positivas:** diagnóstico rápido de gargalos e falhas entre serviços; portável para Azure Monitor/Application Insights.
- **Negativas:** consumo adicional de memória/CPU local quando toda a stack de observabilidade está ativa.
