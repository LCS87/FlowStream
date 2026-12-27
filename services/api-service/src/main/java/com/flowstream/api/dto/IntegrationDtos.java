package com.flowstream.api.dto;

import com.flowstream.api.domain.IntegrationEntity;
import com.flowstream.api.domain.IntegrationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Contratos REST de integracoes (request/response). */
public final class IntegrationDtos {

    private IntegrationDtos() {
    }

    public record CreateIntegrationRequest(
            @NotBlank @Size(max = 36) String sourceId,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 500) String endpointUrl,
            @Size(max = 200) String retryPolicy) {
    }

    public record UpdateStatusRequest(@NotNull IntegrationStatus status) {
    }

    public record IntegrationResponse(
            String id,
            String organizationId,
            String sourceId,
            String name,
            String endpointUrl,
            IntegrationStatus status,
            String retryPolicy,
            Instant createdAt,
            Instant updatedAt) {

        public static IntegrationResponse from(IntegrationEntity entity) {
            return new IntegrationResponse(
                    entity.getId(),
                    entity.getOrganizationId(),
                    entity.getSourceId(),
                    entity.getName(),
                    entity.getEndpointUrl(),
                    entity.getStatus(),
                    entity.getRetryPolicy(),
                    entity.getCreatedAt(),
                    entity.getUpdatedAt());
        }
    }
}
