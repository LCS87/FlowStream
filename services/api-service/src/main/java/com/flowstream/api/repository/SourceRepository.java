package com.flowstream.api.repository;

import com.flowstream.api.domain.SourceEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceRepository extends JpaRepository<SourceEntity, String> {

    Page<SourceEntity> findByOrganizationId(String organizationId, Pageable pageable);

    boolean existsByOrganizationIdAndNameIgnoreCase(String organizationId, String name);

    long countByOrganizationId(String organizationId);
}
