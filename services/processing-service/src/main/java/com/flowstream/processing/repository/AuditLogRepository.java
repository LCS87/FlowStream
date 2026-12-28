package com.flowstream.processing.repository;

import com.flowstream.processing.domain.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Somente insercao/leitura (append-only). */
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, String> {
}
