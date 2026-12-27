package com.flowstream.api.service;

import com.flowstream.api.domain.AuditLogEntity;
import com.flowstream.api.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registro (append-only) e consulta auditada de operacoes. */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(String organizationId, String actor, String action, String entityType, String entityId,
            String details) {
        auditLogRepository.save(
                new AuditLogEntity(organizationId, actor, action, entityType, entityId, details));
    }

    @Transactional(readOnly = true)
    public Page<AuditLogEntity> findByOrganization(String organizationId, Pageable pageable) {
        return auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable);
    }
}
