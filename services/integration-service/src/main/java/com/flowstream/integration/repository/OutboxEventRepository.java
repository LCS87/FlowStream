package com.flowstream.integration.repository;

import com.flowstream.integration.domain.OutboxEventEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, String> {

    /**
     * Batch pendente com lock de linha e SKIP LOCKED: varias instancias do
     * relay podem rodar em paralelo sem disputar as mesmas linhas
     * (PostgreSQL; usado apenas com o relay habilitado).
     */
    @Query(value = """
            SELECT * FROM integration.outbox_events
            WHERE status = 'PENDING'
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEventEntity> findPendingForUpdate(@Param("limit") int limit);

    /** Caminho sem lock nativo (H2/EmbeddedKafka em testes; PostgreSQL usa SKIP LOCKED). */
    List<OutboxEventEntity> findFirst50ByStatusOrderByCreatedAtAsc(OutboxEventEntity.Status status);

    Optional<OutboxEventEntity> findByAggregateId(String aggregateId);
}
