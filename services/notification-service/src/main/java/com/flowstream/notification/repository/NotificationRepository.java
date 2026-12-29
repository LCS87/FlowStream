package com.flowstream.notification.repository;

import com.flowstream.notification.domain.NotificationEntity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, String> {
    Page<NotificationEntity> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);
    Optional<NotificationEntity> findByOrganizationIdAndDedupeKey(String organizationId, String dedupeKey);
}
