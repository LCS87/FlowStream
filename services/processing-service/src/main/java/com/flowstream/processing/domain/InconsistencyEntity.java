package com.flowstream.processing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Inconsistencia de dado identificada no processamento (erro permanente). */
@Entity
@Table(name = "inconsistencies", schema = "processing")
public class InconsistencyEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "event_id", length = 36, nullable = false)
    private String eventId;

    @Column(name = "code", length = 60, nullable = false)
    private String code;

    @Column(name = "detail", length = 500)
    private String detail;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public InconsistencyEntity() {
    }

    public InconsistencyEntity(String organizationId, String eventId, String code, String detail, String payload) {
        this.id = java.util.UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.eventId = eventId;
        this.code = code;
        this.detail = detail;
        this.payload = payload;
        this.createdAt = Instant.now();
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

    public String getCode() {
        return code;
    }

    public String getDetail() {
        return detail;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
