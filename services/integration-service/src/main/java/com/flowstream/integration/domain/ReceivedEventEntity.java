package com.flowstream.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Evento aceito pela ingestao. O estado explicito suporta a consistencia
 * eventual: RECEIVED (aceito, outbox pendente) -> PUBLISHED (no Kafka).
 */
@Entity
@Table(name = "received_events", schema = "integration")
public class ReceivedEventEntity {

    public enum Status {
        RECEIVED,
        PUBLISHED
    }

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "source_id", length = 60, nullable = false)
    private String sourceId;

    @Column(name = "event_type", length = 120, nullable = false)
    private String eventType;

    @Column(name = "schema_version", length = 20, nullable = false)
    private String schemaVersion;

    @Column(name = "idempotency_key", length = 200, nullable = false)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ReceivedEventEntity() {
    }

    public ReceivedEventEntity(String organizationId, String sourceId, String eventType, String schemaVersion,
            String idempotencyKey, String correlationId, String payload, Instant occurredAt) {
        this.id = UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.sourceId = sourceId;
        this.eventType = eventType;
        this.schemaVersion = schemaVersion;
        this.idempotencyKey = idempotencyKey;
        this.correlationId = correlationId;
        this.payload = payload;
        this.occurredAt = occurredAt;
        this.status = Status.RECEIVED;
        this.createdAt = Instant.now();
    }

    public void markPublished() {
        this.status = Status.PUBLISHED;
    }

    public String getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getSourceId() {
        return sourceId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
