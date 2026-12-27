package com.flowstream.integration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Contratos REST da ingestao de eventos e do sync de conectores. */
public final class EventDtos {

    private EventDtos() {
    }

    public record IngestEventRequest(
            @NotBlank @Size(max = 120) String eventType,
            @Size(max = 20) String schemaVersion,
            @Size(max = 60) String sourceId,
            @jakarta.validation.constraints.NotNull Map<String, Object> payload) {
    }

    public record IngestEventResponse(
            String eventId,
            String status,
            String idempotencyKey,
            boolean duplicate) {
    }

    public record SyncResponse(
            String connectorId,
            String status,
            int ingested,
            int duplicates) {
    }
}
