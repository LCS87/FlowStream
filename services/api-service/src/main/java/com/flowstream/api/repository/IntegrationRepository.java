package com.flowstream.api.repository;

import com.flowstream.api.domain.IntegrationEntity;
import com.flowstream.api.domain.IntegrationStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acesso a integracoes sempre escopado por organizacao (multi-tenant). */
public interface IntegrationRepository extends JpaRepository<IntegrationEntity, String> {

    Page<IntegrationEntity> findByOrganizationId(String organizationId, Pageable pageable);

    Optional<IntegrationEntity> findByIdAndOrganizationId(String id, String organizationId);

    long countByOrganizationIdAndStatus(String organizationId, IntegrationStatus status);

    long countByOrganizationId(String organizationId);
}
