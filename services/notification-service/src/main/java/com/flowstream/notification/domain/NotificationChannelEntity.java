package com.flowstream.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notification_channels", schema = "notification")
public class NotificationChannelEntity {

    @Id
    private String id;

    @Column(name = "organization_id", nullable = false)
    private String organizationId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "type", nullable = false)
    private String type;

    @Column(name = "target_url", nullable = false, length = 1000)
    private String targetUrl;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected NotificationChannelEntity() {}

    public NotificationChannelEntity(String id, String organizationId, String name, String type,
                                     String targetUrl, boolean active, Instant createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.type = type;
        this.targetUrl = targetUrl;
        this.active = active;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getOrganizationId() { return organizationId; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getTargetUrl() { return targetUrl; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
