# ADR-0001 — Microsserviços em Monorepo

- **Status:** Aceita
- **Data:** 2026-12-27

## Contexto
O FlowStream envolve responsabilidades distintas com perfis de carga e falha diferentes (gateway de borda, ingestão/conectores externos, processamento assíncrono/batch e notificações). Ao mesmo tempo, o projeto é desenvolvido inicialmente por uma única pessoa.

## Decisão
Adotar **arquitetura de microsserviços** (`gateway`, `api`, `integration`, `processing`, `notification`) versionada em **monorepo** junto com `frontend/` e `infra/`.

## Consequências
- **Positivas:** fronteiras claras de domínio e escala, evolução sincronizada de contratos e docs, CI único mais simples de manter.
- **Negativas:** maior custo operacional local (múltiplos serviços/contêineres) — mitigado por Docker Compose modular e execução incremental por fases.
