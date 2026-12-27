package com.flowstream.api.dto;

import com.flowstream.api.domain.SourceEntity;
import com.flowstream.api.domain.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Contratos REST de fontes de dados (request/response). */
public final class SourceDtos {

    private SourceDtos() {
    }

    public record CreateSourceRequest(
            @NotBlank @Size(max = 120) String name,
            @NotNull SourceType type,
            @Size(max = 500) String description) {
    }

    public record SourceResponse(
            String id,
            String organizationId,
            String name,
            SourceType type,
            String description,
            Instant createdAt) {

        public static SourceResponse from(SourceEntity entity) {
            return new SourceResponse(
                    entity.getId(),
                    entity.getOrganizationId(),
                    entity.getName(),
                    entity.getType(),
                    entity.getDescription(),
                    entity.getCreatedAt());
        }
    }
}
