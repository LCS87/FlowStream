package com.flowstream.api.service;

import com.flowstream.api.domain.SourceEntity;
import com.flowstream.api.domain.error.ConflictException;
import com.flowstream.api.dto.SourceDtos.CreateSourceRequest;
import com.flowstream.api.repository.SourceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso de fontes de dados, sempre no tenant do principal. */
@Service
public class SourceService {

    private final SourceRepository sourceRepository;
    private final AuditService auditService;

    public SourceService(SourceRepository sourceRepository, AuditService auditService) {
        this.sourceRepository = sourceRepository;
        this.auditService = auditService;
    }

    @Transactional
    public SourceEntity create(String organizationId, String actor, CreateSourceRequest request) {
        if (sourceRepository.existsByOrganizationIdAndNameIgnoreCase(organizationId, request.name())) {
            throw new ConflictException("Fonte com o mesmo nome ja existe nesta organizacao");
        }
        SourceEntity entity = new SourceEntity(
                organizationId, request.name(), request.type(), request.description());
        SourceEntity saved = sourceRepository.save(entity);
        auditService.record(organizationId, actor, "SOURCE_CREATED", "Source", saved.getId(),
                "name=%s;type=%s".formatted(saved.getName(), saved.getType()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<SourceEntity> list(String organizationId, Pageable pageable) {
        return sourceRepository.findByOrganizationId(organizationId, pageable);
    }
}
