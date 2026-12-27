package com.flowstream.api.dto;

/** Contratos REST dos KPIs do dashboard operacional. */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record OverviewResponse(
            String organizationId,
            long totalSources,
            long totalIntegrations,
            long activeIntegrations,
            long degradedIntegrations,
            long pausedIntegrations,
            long errorIntegrations) {
    }
}
