CREATE SCHEMA IF NOT EXISTS notification;

CREATE TABLE IF NOT EXISTS notification.notifications (
    id VARCHAR(64) PRIMARY KEY,
    organization_id VARCHAR(64) NOT NULL,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(4000) NOT NULL,
    dedupe_key VARCHAR(300) NOT NULL,
    source_event_id VARCHAR(64),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_notifications_org_dedupe UNIQUE (organization_id, dedupe_key)
);

CREATE INDEX IF NOT EXISTS idx_notifications_org_created
    ON notification.notifications (organization_id, created_at DESC);

CREATE TABLE IF NOT EXISTS notification.notification_channels (
    id VARCHAR(64) PRIMARY KEY,
    organization_id VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    type VARCHAR(40) NOT NULL,
    target_url VARCHAR(1000) NOT NULL,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_notification_channels_org_name UNIQUE (organization_id, name)
);

CREATE INDEX IF NOT EXISTS idx_notification_channels_org
    ON notification.notification_channels (organization_id, created_at DESC);
