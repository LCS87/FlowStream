-- FlowStream processing-service - schema inicial (Flyway)

CREATE SCHEMA IF NOT EXISTS processing;

CREATE TABLE IF NOT EXISTS processing.processed_events (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    event_id         VARCHAR(36)   NOT NULL,
    organization_id  VARCHAR(36)   NOT NULL,
    source_id        VARCHAR(60),
    event_type       VARCHAR(120)  NOT NULL,
    idempotency_key  VARCHAR(200) NOT NULL,
    payload          TEXT,
    processed_at     TIMESTAMP    NOT NULL,
    CONSTRAINT uq_processed_org_idem UNIQUE (organization_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_processed_events_org ON processing.processed_events (organization_id);
CREATE INDEX IF NOT EXISTS idx_processed_events_event ON processing.processed_events (organization_id, event_id);

CREATE TABLE IF NOT EXISTS processing.inconsistencies (
    id               VARCHAR(36)  NOT NULL PRIMARY KEY,
    organization_id  VARCHAR(36)  NOT NULL,
    event_id         VARCHAR(36)  NOT NULL,
    code             VARCHAR(60)  NOT NULL,
    detail           VARCHAR(500),
    payload          TEXT,
    created_at       TIMESTAMP    NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_inconsistencies_org ON processing.inconsistencies (organization_id);

CREATE TABLE IF NOT EXISTS processing.dlq_messages (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    organization_id  VARCHAR(36)   NOT NULL,
    event_id         VARCHAR(36),
    topic            VARCHAR(120) NOT NULL,
    payload          TEXT          NOT NULL,
    reason           VARCHAR(500),
    retry_count      INT           NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMP     NOT NULL,
    requeued_at      TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dlq_messages_org ON processing.dlq_messages (organization_id);

CREATE TABLE IF NOT EXISTS processing.batch_jobs (
    id                  VARCHAR(36)  NOT NULL PRIMARY KEY,
    organization_id     VARCHAR(36)  NOT NULL,
    file_name           VARCHAR(200) NOT NULL,
    total_read          INT          NOT NULL,
    total_processed     INT          NOT NULL,
    total_inconsistent  INT          NOT NULL,
    total_skipped       INT          NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    created_at          TIMESTAMP    NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_batch_jobs_org ON processing.batch_jobs (organization_id);

CREATE TABLE IF NOT EXISTS processing.audit_logs (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    organization_id  VARCHAR(36)   NOT NULL,
    actor            VARCHAR(120)  NOT NULL,
    action           VARCHAR(60)   NOT NULL,
    entity_type      VARCHAR(60)   NOT NULL,
    entity_id        VARCHAR(36),
    details          VARCHAR(2000),
    created_at       TIMESTAMP     NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_processing_audit_org_created
    ON processing.audit_logs (organization_id, created_at DESC);
