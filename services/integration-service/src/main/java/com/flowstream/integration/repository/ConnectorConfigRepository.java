package com.flowstream.integration.repository;

import com.flowstream.integration.domain.ConnectorConfigEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConnectorConfigRepository extends JpaRepository<ConnectorConfigEntity, String> {

    Optional<ConnectorConfigEntity> findByIdAndOrganizationId(String id, String organizationId);
}
