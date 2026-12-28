package com.flowstream.processing.repository;

import com.flowstream.processing.domain.InconsistencyEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InconsistencyRepository extends JpaRepository<InconsistencyEntity, String> {

    Page<InconsistencyEntity> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);

    boolean existsByOrganizationIdAndEventId(String organizationId, String eventId);
}
