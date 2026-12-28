package com.flowstream.processing.dto;

import com.flowstream.processing.domain.BatchJobEntity;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.domain.InconsistencyEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Contratos REST do processing-service. */
public final class ProcessingDtos {

    private ProcessingDtos() {
    }

    public record BatchImportRequest(
            @NotBlank @Size(max = 200) String fileName,
            @jakarta.validation.constraints.NotNull String content) {
    }

    public record BatchJobResponse(
            String jobId,
            String fileName,
            int totalRead,
            int totalProcessed,
            int totalInconsistent,
            int totalSkipped,
            String status) {

        public static BatchJobResponse from(BatchJobEntity entity) {
            return new BatchJobResponse(
                    entity.getId(),
                    entity.getFileName(),
                    entity.getTotalRead(),
                    entity.getTotalProcessed(),
                    entity.getTotalInconsistent(),
                    entity.getTotalSkipped(),
                    entity.getStatus());
        }
    }

    public record EventStatusResponse(String eventId, String status) {
    }

    public record InconsistencyResponse(
            String id,
            String organizationId,
            String eventId,
            String code,
            String detail,
            String createdAtIso) {

        public static InconsistencyResponse from(InconsistencyEntity entity) {
            return new InconsistencyResponse(
                    entity.getId(),
                    entity.getOrganizationId(),
                    entity.getEventId(),
                    entity.getCode(),
                    entity.getDetail(),
                    entity.getCreatedAt() == null ? null : entity.getCreatedAt().toString());
        }
    }

    public record DlqMessageResponse(
            String id,
            String organizationId,
            String eventId,
            String topic,
            String reason,
            int retryCount,
            String status) {

        public static DlqMessageResponse from(DlqMessageEntity entity) {
            return new DlqMessageResponse(
                    entity.getId(),
                    entity.getOrganizationId(),
                    entity.getEventId(),
                    entity.getTopic(),
                    entity.getReason(),
                    entity.getRetryCount(),
                    entity.getStatus().name());
        }
    }

    public record ReplayResponse(String messageId, String status) {
    }
}
