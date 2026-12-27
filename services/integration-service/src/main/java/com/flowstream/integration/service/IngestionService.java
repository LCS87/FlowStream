package com.flowstream.integration.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.domain.ReceivedEventEntity;
import com.flowstream.integration.dto.EventDtos.IngestEventRequest;
import com.flowstream.integration.dto.EventDtos.IngestEventResponse;
import com.flowstream.integration.messaging.EventEnvelope;
import com.flowstream.integration.repository.OutboxEventRepository;
import com.flowstream.integration.repository.ReceivedEventRepository;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ingestao de eventos com Transactional Outbox: o evento recebido e a linha
 * do outbox sao gravados NA MESMA transacao PostgreSQL (sem dual-write). O
 * relay publica no Kafka depois e marca SENT (consistencia eventual).
 *
 * <p>Idempotencia de borda: (organization_id, idempotency_key) unique no
 * banco; reenvio com a mesma chave devolve o MESMO eventId como duplicado.</p>
 */
@Service
public class IngestionService {

    public static final String TOPIC_RAW = "flowstream.events.raw";

    private final ReceivedEventRepository receivedEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Value("${flowstream.events.default-schema-version:1.0}")
    private String defaultSchemaVersion;

    public IngestionService(
            ReceivedEventRepository receivedEventRepository,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper) {
        this.receivedEventRepository = receivedEventRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public IngestEventResponse ingest(
            String organizationId,
            String idempotencyKey,
            String correlationId,
            String rawPayload,
            String eventType,
            String schemaVersion,
            String sourceId,
            Instant occurredAt,
            Map<String, Object> payloadForEnvelope) {
        var existing = receivedEventRepository.findByOrganizationIdAndIdempotencyKey(organizationId,
                idempotencyKey);
        if (existing.isPresent()) {
            return new IngestEventResponse(
                    existing.get().getId(), existing.get().getStatus().name(), idempotencyKey, true);
        }

        ReceivedEventEntity event = new ReceivedEventEntity(
                organizationId,
                sourceId,
                eventType,
                schemaVersion == null || schemaVersion.isBlank() ? defaultSchemaVersion : schemaVersion,
                idempotencyKey,
                correlationId,
                rawPayload,
                occurredAt == null ? Instant.now() : occurredAt);
        ReceivedEventEntity saved = receivedEventRepository.save(event);

        String envelopeJson = envelopeJson(saved, payloadForEnvelope);
        OutboxEventEntity outbox = new OutboxEventEntity(
                "ReceivedEvent",
                saved.getId(),
                TOPIC_RAW,
                "%s:%s".formatted(organizationId, saved.getSourceId()),
                envelopeJson,
                correlationId,
                organizationId,
                saved.getEventType(),
                saved.getSchemaVersion());
        outboxEventRepository.save(outbox);

        return new IngestEventResponse(saved.getId(), saved.getStatus().name(), idempotencyKey, false);
    }

    @Transactional
    public IngestEventResponse ingestRest(
            String organizationId, String idempotencyKey, String correlationId, IngestEventRequest request) {
        String payloadJson = writeJson(request.payload());
        return ingest(
                organizationId,
                idempotencyKey,
                correlationId,
                payloadJson,
                request.eventType(),
                request.schemaVersion(),
                request.sourceId() == null || request.sourceId().isBlank() ? "api" : request.sourceId(),
                null,
                request.payload());
    }

    private String envelopeJson(ReceivedEventEntity event, Map<String, Object> payload) {
        EventEnvelope envelope = new EventEnvelope(
                event.getId(),
                event.getEventType(),
                event.getSchemaVersion(),
                event.getOrganizationId(),
                event.getSourceId(),
                event.getIdempotencyKey(),
                event.getOccurredAt(),
                event.getCreatedAt(),
                event.getCorrelationId(),
                payload);
        return writeJson(envelope);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao serializar envelope do evento", e);
        }
    }
}
