package com.flowstream.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Conector externo (API REST) cadastrado para coleta periodica/on-demand. */
@Entity
@Table(name = "connector_configs", schema = "integration")
public class ConnectorConfigEntity {

    public enum Status {
        ACTIVE,
        DEGRADED,
        PAUSED
    }

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "endpoint_url", nullable = false)
    private String endpointUrl;

    @Column(name = "event_type", nullable = false, length = 120)
    private String eventType;

    @Column(name = "source_id", nullable = false, length = 60)
    private String sourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ConnectorConfigEntity() {
    }

    public ConnectorConfigEntity(
            String organizationId, String name, String endpointUrl, String eventType, String sourceId) {
        this.id = UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.name = name;
        this.endpointUrl = endpointUrl;
        this.eventType = eventType;
        this.sourceId = sourceId;
        this.status = Status.ACTIVE;
        this.createdAt = Instant.now();
    }

    public void markDegraded() {
        this.status = Status.DEGRADED;
    }

    public void markActive() {
        this.status = Status.ACTIVE;
    }

    public String getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getName() {
        return name;
    }

    public String getEndpointUrl() {
        return endpointUrl;
    }

    public String getEventType() {
        return eventType;
    }

    public String getSourceId() {
        return sourceId;
    }

    public Status getStatus() {
        return status;
    }
}
