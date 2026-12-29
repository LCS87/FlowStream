package com.flowstream.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications", schema = "notification")
public class NotificationEntity {

    @Id
    private String id;

    @Column(name = "organization_id", nullable = false)
    private String organizationId;

    @Column(name = "type", nullable = false)
    private String type;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "message", nullable = false, length = 4000)
    private String message;

    @Column(name = "dedupe_key", nullable = false)
    private String dedupeKey;

    @Column(name = "source_event_id")
    private String sourceEventId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected NotificationEntity() {}

    public NotificationEntity(String id, String organizationId, String type, String title, String message,
                              String dedupeKey, String sourceEventId, String status, Instant createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.dedupeKey = dedupeKey;
        this.sourceEventId = sourceEventId;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getOrganizationId() { return organizationId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getDedupeKey() { return dedupeKey; }
    public String getSourceEventId() { return sourceEventId; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
}
