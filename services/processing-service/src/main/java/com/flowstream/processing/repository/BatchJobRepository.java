package com.flowstream.processing.repository;

import com.flowstream.processing.domain.BatchJobEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchJobRepository extends JpaRepository<BatchJobEntity, String> {

    Optional<BatchJobEntity> findByIdAndOrganizationId(String id, String organizationId);
}
