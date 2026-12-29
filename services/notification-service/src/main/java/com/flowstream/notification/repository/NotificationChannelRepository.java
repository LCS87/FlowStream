package com.flowstream.notification.repository;

import com.flowstream.notification.domain.NotificationChannelEntity;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationChannelRepository extends JpaRepository<NotificationChannelEntity, String> {
    Page<NotificationChannelEntity> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);
    List<NotificationChannelEntity> findByOrganizationIdAndActiveTrue(String organizationId);
    boolean existsByOrganizationIdAndName(String organizationId, String name);
}
