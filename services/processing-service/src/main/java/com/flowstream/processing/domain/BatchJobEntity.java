package com.flowstream.processing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Execucao de importacao de lote (CSV/JSON) com contadores por resultado. */
@Entity
@Table(name = "batch_jobs", schema = "processing")
public class BatchJobEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false, updatable = false)
    private String organizationId;

    @Column(name = "file_name", length = 200, nullable = false)
    private String fileName;

    @Column(name = "total_read", nullable = false)
    private int totalRead;

    @Column(name = "total_processed", nullable = false)
    private int totalProcessed;

    @Column(name = "total_inconsistent", nullable = false)
    private int totalInconsistent;

    @Column(name = "total_skipped", nullable = false)
    private int totalSkipped;

    @Column(name = "status", length = 20, nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public BatchJobEntity() {
    }

    public BatchJobEntity(String organizationId, String fileName, int totalRead, int totalProcessed,
            int totalInconsistent, int totalSkipped) {
        this.id = java.util.UUID.randomUUID().toString();
        this.organizationId = organizationId;
        this.fileName = fileName;
        this.totalRead = totalRead;
        this.totalProcessed = totalProcessed;
        this.totalInconsistent = totalInconsistent;
        this.totalSkipped = totalSkipped;
        this.status = "COMPLETED";
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getFileName() {
        return fileName;
    }

    public int getTotalRead() {
        return totalRead;
    }

    public int getTotalProcessed() {
        return totalProcessed;
    }

    public int getTotalInconsistent() {
        return totalInconsistent;
    }

    public int getTotalSkipped() {
        return totalSkipped;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
