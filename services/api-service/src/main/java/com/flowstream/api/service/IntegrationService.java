package com.flowstream.api.service;

import com.flowstream.api.domain.IntegrationEntity;
import com.flowstream.api.domain.IntegrationStatus;
import com.flowstream.api.domain.error.ConflictException;
import com.flowstream.api.domain.error.NotFoundException;
import com.flowstream.api.dto.IntegrationDtos.CreateIntegrationRequest;
import com.flowstream.api.repository.IntegrationRepository;
import com.flowstream.api.repository.SourceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso de integracoes, sempre no tenant do principal. */
@Service
public class IntegrationService {

    private final IntegrationRepository integrationRepository;
    private final SourceRepository sourceRepository;
    private final AuditService auditService;

    public IntegrationService(
            IntegrationRepository integrationRepository,
            SourceRepository sourceRepository,
            AuditService auditService) {
        this.integrationRepository = integrationRepository;
        this.sourceRepository = sourceRepository;
        this.auditService = auditService;
    }

    @Transactional
    public IntegrationEntity create(String organizationId, String actor, CreateIntegrationRequest request) {
        if (!sourceRepository.existsById(request.sourceId())) {
            throw new NotFoundException("Source", request.sourceId());
        }
        // Isolamento multi-tenant: a fonte precisa pertencer a mesma organizacao.
        var source = sourceRepository.findById(request.sourceId()).orElseThrow();
        if (!source.getOrganizationId().equals(organizationId)) {
            throw new NotFoundException("Source", request.sourceId());
        }
        IntegrationEntity entity = new IntegrationEntity(
                organizationId,
                request.sourceId(),
                request.name(),
                request.endpointUrl(),
                request.retryPolicy());
        IntegrationEntity saved = integrationRepository.save(entity);
        auditService.record(organizationId, actor, "INTEGRATION_CREATED", "Integration", saved.getId(),
                "name=%s;sourceId=%s".formatted(saved.getName(), saved.getSourceId()));
        return saved;
    }

    @Transactional
    public IntegrationEntity changeStatus(
            String organizationId, String actor, String integrationId, IntegrationStatus newStatus) {
        IntegrationEntity entity = integrationRepository
                .findByIdAndOrganizationId(integrationId, organizationId)
                .orElseThrow(() -> new NotFoundException("Integration", integrationId));
        IntegrationStatus previous = entity.getStatus();
        entity.changeStatus(newStatus);
        auditService.record(organizationId, actor, "INTEGRATION_STATUS_CHANGED", "Integration", entity.getId(),
                "from=%s;to=%s".formatted(previous, newStatus));
        return entity;
    }

    @Transactional(readOnly = true)
    public Page<IntegrationEntity> list(String organizationId, Pageable pageable) {
        return integrationRepository.findByOrganizationId(organizationId, pageable);
    }

    @Transactional(readOnly = true)
    public long countByStatus(String organizationId, IntegrationStatus status) {
        return integrationRepository.countByOrganizationIdAndStatus(organizationId, status);
    }
}
