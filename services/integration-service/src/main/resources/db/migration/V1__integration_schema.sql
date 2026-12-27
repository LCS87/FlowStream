-- FlowStream integration-service - schema inicial (Flyway)
-- Ingestao + Transactional Outbox no mesmo schema transacional.

CREATE SCHEMA IF NOT EXISTS integration;

CREATE TABLE IF NOT EXISTS integration.received_events (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    organization_id  VARCHAR(36)   NOT NULL,
    source_id        VARCHAR(60)   NOT NULL,
    event_type       VARCHAR(120)  NOT NULL,
    schema_version   VARCHAR(20)   NOT NULL,
    idempotency_key  VARCHAR(200)  NOT NULL,
    correlation_id    VARCHAR(64),
    payload          TEXT          NOT NULL,
    occurred_at      TIMESTAMP     NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMP     NOT NULL,
    CONSTRAINT uq_received_events_org_idem UNIQUE (organization_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_received_events_org ON integration.received_events (organization_id);

CREATE TABLE IF NOT EXISTS integration.outbox_events (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    aggregate_type   VARCHAR(60)   NOT NULL,
    aggregate_id     VARCHAR(36)   NOT NULL,
    topic            VARCHAR(120) NOT NULL,
    partition_key    VARCHAR(120) NOT NULL,
    payload          TEXT          NOT NULL,
    correlation_id    VARCHAR(64),
    organization_id  VARCHAR(36)   NOT NULL,
    event_type       VARCHAR(120)   NOT NULL,
    schema_version   VARCHAR(20)   NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    attempts         INT           NOT NULL,
    created_at       TIMESTAMP     NOT NULL,
    sent_at          TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_outbox_status_created ON integration.outbox_events (status, created_at);
CREATE INDEX IF NOT EXISTS idx_outbox_aggregate ON integration.outbox_events (aggregate_id);

CREATE TABLE IF NOT EXISTS integration.connector_configs (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    organization_id  VARCHAR(36)   NOT NULL,
    name             VARCHAR(120)  NOT NULL,
    endpoint_url     VARCHAR(500) NOT NULL,
    event_type       VARCHAR(120)  NOT NULL,
    source_id        VARCHAR(60)   NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMP     NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_connector_configs_org ON integration.connector_configs (organization_id);
