package com.flowstream.api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "integrations", schema = "api")
public class IntegrationEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "source_id", length = 36, nullable = false)
    private String sourceId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "endpoint_url", nullable = false)
    private String endpointUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private IntegrationStatus status;

    @Column(name = "retry_policy")
    private String retryPolicy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public IntegrationEntity() {
    }

    public IntegrationEntity(
            String organizationId, String sourceId, String name, String endpointUrl, String retryPolicy) {
        this.id = UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.sourceId = sourceId;
        this.name = name;
        this.endpointUrl = endpointUrl;
        this.status = IntegrationStatus.ACTIVE;
        this.retryPolicy = retryPolicy;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void changeStatus(IntegrationStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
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

    public String getName() {
        return name;
    }

    public String getEndpointUrl() {
        return endpointUrl;
    }

    public IntegrationStatus getStatus() {
        return status;
    }

    public String getRetryPolicy() {
        return retryPolicy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
