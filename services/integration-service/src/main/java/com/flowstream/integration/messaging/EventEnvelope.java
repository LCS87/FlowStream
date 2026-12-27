package com.flowstream.integration.messaging;

import java.time.Instant;
import java.util.Map;

/**
 * Envelope canonico publicado no Kafka (contrato docs/03-contratos-e-topicos).
 */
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
}
