package com.flowstream.processing.repository;

import com.flowstream.processing.domain.DlqMessageEntity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DlqMessageRepository extends JpaRepository<DlqMessageEntity, String> {

    Page<DlqMessageEntity> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);

    Optional<DlqMessageEntity> findByIdAndOrganizationId(String id, String organizationId);
}
