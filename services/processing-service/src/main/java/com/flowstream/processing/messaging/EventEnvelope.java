package com.flowstream.processing.messaging;

import java.time.Instant;
import java.util.Map;

/** Envelope canonico consumido do Kafka (contrato docs/03). */
public record EventEnvelope(
        String eventId,
        String eventType,
        String schemaVersion,
        String organizationId,
        String sourceId,
        String idempotencyKey,
        Instant occurredAt,
        Instant ingestedAt,
        String correlationId,
        Map<String, Object> payload) {

    public boolean isValid() {
        return eventId != null && !eventId.isBlank()
                && eventType != null && !eventType.isBlank()
                && organizationId != null && !organizationId.isBlank()
                && idempotencyKey != null && !idempotencyKey.isBlank()
                && payload != null && !payload.isEmpty();
    }
}
