package com.flowstream.api.service;

import com.flowstream.api.domain.IntegrationStatus;
import com.flowstream.api.dto.DashboardDtos.OverviewResponse;
import com.flowstream.api.repository.IntegrationRepository;
import com.flowstream.api.repository.SourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** KPIs agregados por organizacao (base para o painel da Fase 5). */
@Service
public class DashboardService {

    private final SourceRepository sourceRepository;
    private final IntegrationRepository integrationRepository;

    public DashboardService(SourceRepository sourceRepository, IntegrationRepository integrationRepository) {
        this.sourceRepository = sourceRepository;
        this.integrationRepository = integrationRepository;
    }

    @Transactional(readOnly = true)
    public OverviewResponse overview(String organizationId) {
        return new OverviewResponse(
                organizationId,
                sourceRepository.countByOrganizationId(organizationId),
                integrationRepository.countByOrganizationId(organizationId),
                integrationRepository.countByOrganizationIdAndStatus(organizationId, IntegrationStatus.ACTIVE),
                integrationRepository.countByOrganizationIdAndStatus(organizationId, IntegrationStatus.DEGRADED),
                integrationRepository.countByOrganizationIdAndStatus(organizationId, IntegrationStatus.PAUSED),
                integrationRepository.countByOrganizationIdAndStatus(organizationId, IntegrationStatus.ERROR));
    }
}
