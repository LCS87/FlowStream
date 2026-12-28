package com.flowstream.processing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Evento canonico processado; unique (organization_id, idempotency_key). */
@Entity
@Table(name = "processed_events", schema = "processing")
public class ProcessedEventEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "event_id", length = 36, nullable = false, updatable = false)
    private String eventId;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "source_id", length = 60)
    private String sourceId;

    @Column(name = "event_type", length = 120, nullable = false)
    private String eventType;

    @Column(name = "idempotency_key", length = 200, nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    public ProcessedEventEntity() {
    }

    public ProcessedEventEntity(String eventId, String organizationId, String sourceId, String eventType,
            String idempotencyKey, String payload) {
        this.id = java.util.UUID.randomUUID().toString();
        this.eventId = eventId;
        this.organizationId = organizationId;
        this.sourceId = sourceId;
        this.eventType = eventType;
        this.idempotencyKey = idempotencyKey;
        this.payload = payload;
        this.processedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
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

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
