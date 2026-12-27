package com.flowstream.api.dto;

import com.flowstream.api.domain.AuditLogEntity;
import java.time.Instant;

/** Contratos REST da trilha de auditoria. */
public final class AuditDtos {

    private AuditDtos() {
    }

    public record AuditLogResponse(
            String id,
            String organizationId,
            String actor,
            String action,
            String entityType,
            String entityId,
            String details,
            String createdAtIso) {

        public static AuditLogResponse from(AuditLogEntity entity) {
            return new AuditLogResponse(
                    entity.getId(),
                    entity.getOrganizationId(),
                    entity.getActor(),
                    entity.getAction(),
                    entity.getEntityType(),
                    entity.getEntityId(),
                    entity.getDetails(),
                    entity.getCreatedAt() == null ? null : entity.getCreatedAt().toString());
        }
    }
}
