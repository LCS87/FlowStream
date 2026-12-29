package com.flowstream.api.dto;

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
