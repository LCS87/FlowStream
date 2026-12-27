-- FlowStream api-service - schema inicial (Flyway)
-- Escopo multi-tenant: toda tabela carrega organization_id e os indices
-- sao compostos por organizacao para isolamento e performance.

CREATE SCHEMA IF NOT EXISTS api;

CREATE TABLE IF NOT EXISTS api.sources (
    id              VARCHAR(36)  NOT NULL PRIMARY KEY,
    organization_id VARCHAR(36)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    type            VARCHAR(20)  NOT NULL,
    description     VARCHAR(500),
    created_at      TIMESTAMP    NOT NULL,
    CONSTRAINT uq_sources_org_name UNIQUE (organization_id, name)
);

CREATE INDEX IF NOT EXISTS idx_sources_org ON api.sources (organization_id);

CREATE TABLE IF NOT EXISTS api.integrations (
    id              VARCHAR(36)  NOT NULL PRIMARY KEY,
    organization_id VARCHAR(36)  NOT NULL,
    source_id       VARCHAR(36)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    endpoint_url    VARCHAR(500) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    retry_policy    VARCHAR(200),
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_integrations_org ON api.integrations (organization_id);
CREATE INDEX IF NOT EXISTS idx_integrations_org_status ON api.integrations (organization_id, status);

CREATE TABLE IF NOT EXISTS api.audit_logs (
    id              VARCHAR(36)   NOT NULL PRIMARY KEY,
    organization_id VARCHAR(36)   NOT NULL,
    actor           VARCHAR(120)  NOT NULL,
    action          VARCHAR(60)   NOT NULL,
    entity_type     VARCHAR(60)   NOT NULL,
    entity_id       VARCHAR(36),
    details         VARCHAR(2000),
    created_at      TIMESTAMP     NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_org_created
    ON api.audit_logs (organization_id, created_at DESC);
