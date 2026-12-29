package com.flowstream.integration.repository;

import com.flowstream.integration.domain.OutboxEventEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, String> {

    @Query(value = """
            SELECT * FROM integration.outbox_events
            WHERE status = 'PENDING'
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEventEntity> findPendingForUpdate(@Param("limit") int limit);

    List<OutboxEventEntity> findFirst50ByStatusOrderByCreatedAtAsc(OutboxEventEntity.Status status);

    Optional<OutboxEventEntity> findByAggregateId(String aggregateId);
}
