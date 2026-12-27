package com.flowstream.integration.repository;

import com.flowstream.integration.domain.ReceivedEventEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Eventos recebidos; dedupe duravel por (organizacao, idempotency_key). */
public interface ReceivedEventRepository extends JpaRepository<ReceivedEventEntity, String> {

    Optional<ReceivedEventEntity> findByOrganizationIdAndIdempotencyKey(String organizationId, String idempotencyKey);
}
