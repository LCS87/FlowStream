package com.flowstream.processing.repository;

import com.flowstream.processing.domain.ProcessedEventEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEventEntity, String> {

    Optional<ProcessedEventEntity> findByOrganizationIdAndIdempotencyKey(String organizationId, String idempotencyKey);

    Optional<ProcessedEventEntity> findByOrganizationIdAndEventId(String organizationId, String eventId);
}
