# ADR-0002 — Java 21, Spring Boot 3.4.x, Spring Cloud 2024.0.x e Kafka (KRaft)

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
Precisamos de uma stack madura para microsserviços, mensageria, batch, resiliência e observabilidade, mantendo compatibilidade oficial entre Spring Boot e Spring Cloud.

## Decisão
- **Java 21 LTS**
- **Spring Boot 3.4.x** alinhado oficialmente ao **Spring Cloud 2024.0.x** (Gateway, OpenFeign)
- **Apache Kafka em modo KRaft** (sem ZooKeeper)

## Consequências
- **Positivas:** ecossistema integrado (Spring Security, Kafka, Batch, Data JPA/Mongo, Actuator, Micrometer), menos componentes no Compose sem ZooKeeper.
- **Negativas:** atenção à matriz de compatibilidade ao atualizar Boot/Cloud no futuro.
