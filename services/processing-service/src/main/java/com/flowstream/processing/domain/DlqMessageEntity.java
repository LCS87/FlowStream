package com.flowstream.processing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Mensagem na DLQ com motivo, contador de tentativas e estado de replay. */
@Entity
@Table(name = "dlq_messages", schema = "processing")
public class DlqMessageEntity {

    public enum Status {
        DLQ,
        REQUEUED
    }

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "topic", length = 120, nullable = false)
    private String topic;

    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "requeued_at")
    private Instant requeuedAt;

    public DlqMessageEntity() {
    }

    public DlqMessageEntity(String organizationId, String eventId, String topic, String payload, String reason,
            int retryCount) {
        this.id = java.util.UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.eventId = eventId;
        this.topic = topic;
        this.payload = payload;
        this.reason = reason;
        this.retryCount = retryCount;
        this.status = Status.DLQ;
        this.createdAt = Instant.now();
    }

    public void markRequeued() {
        this.status = Status.REQUEUED;
        this.requeuedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getEventId() {
        return eventId;
    }

    public String getTopic() {
        return topic;
    }

    public String getPayload() {
        return payload;
    }

    public String getReason() {
        return reason;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRequeuedAt() {
        return requeuedAt;
    }
}
