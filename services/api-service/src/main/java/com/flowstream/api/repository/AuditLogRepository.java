package com.flowstream.api.repository;

import com.flowstream.api.domain.AuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Trilha de auditoria somente-leitura por design (append-only). */
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, String> {

    Page<AuditLogEntity> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);
}
