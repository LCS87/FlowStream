package com.flowstream.processing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.domain.InconsistencyEntity;
import com.flowstream.processing.domain.ProcessedEventEntity;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.messaging.KafkaEventPublisher;
import com.flowstream.processing.messaging.Topics;
import com.flowstream.processing.repository.DlqMessageRepository;
import com.flowstream.processing.repository.InconsistencyRepository;
import com.flowstream.processing.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Processamento do envelope canonico: idempotencia em duas camadas (Redis
 * fast-path + UNIQUE duravel no PostgreSQL), validacao permanente (erro de
 * dado -> inconsistencies + DLQ) e publicacao do evento processado. Falhas
 * transitórias (banco/Kafka indisponivel) propagam RetryableProcessingException
 * para o roteador de retry/DLQ.
 */
@Service
public class EventProcessor {

    public enum Outcome {
        PROCESSED,
        DUPLICATE,
        INCONSISTENT
    }

    private static final Logger log = LoggerFactory.getLogger(EventProcessor.class);

    private final ProcessedEventRepository processedEventRepository;
    private final InconsistencyRepository inconsistencyRepository;
    private final DlqMessageRepository dlqMessageRepository;
    private final IdempotencyService idempotencyService;
    private final KafkaEventPublisher publisher;
    private final ObjectMapper objectMapper;

    public EventProcessor(
            ProcessedEventRepository processedEventRepository,
            InconsistencyRepository inconsistencyRepository,
            DlqMessageRepository dlqMessageRepository,
            IdempotencyService idempotencyService,
            KafkaEventPublisher publisher,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.inconsistencyRepository = inconsistencyRepository;
        this.dlqMessageRepository = dlqMessageRepository;
        this.idempotencyService = idempotencyService;
        this.publisher = publisher;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Outcome process(String envelopeJson, EventEnvelope envelope) {
        String organizationId = envelope.organizationId();

        // Camada 1: fast-path Redis (SET NX EX).
        if (!idempotencyService.tryAcquire(organizationId, envelope.idempotencyKey())) {
            log.info("Evento duplicado (redis) org={} eventId={}", organizationId, envelope.eventId());
            return Outcome.DUPLICATE;
        }

        // Camada 2: garantia duravel no PostgreSQL.
        if (processedEventRepository
                .findByOrganizationIdAndIdempotencyKey(organizationId, envelope.idempotencyKey())
                .isPresent()) {
            log.info("Evento duplicado (postgres) org={} eventId={}", organizationId, envelope.eventId());
            return Outcome.DUPLICATE;
        }

        if (!envelope.isValid()) {
            String code = envelope.eventId() == null || envelope.eventId().isBlank()
                    ? "MISSING_EVENT_ID"
                    : (envelope.payload() == null || envelope.payload().isEmpty()
                            ? "EMPTY_PAYLOAD"
                            : "INVALID_ENVELOPE");
            inconsistencyRepository.save(new InconsistencyEntity(
                    organizationId,
                    orDash(envelope.eventId()),
                    code,
                    "Envelope invalido para o modelo canonico",
                    envelopeJson));
            publisher.publishDlq(
                    envelopeJson, organizationId, orDash(envelope.sourceId()), orDash(envelope.eventType()), 0);
            dlqMessageRepository.save(new DlqMessageEntity(
                    organizationId,
                    envelope.eventId(),
                    Topics.DLQ,
                    envelopeJson,
                    "Envelope canonico invalido",
                    0));
            return Outcome.INCONSISTENT;
        }

        try {
            String payloadJson = writePayload(envelope.payload());
            ProcessedEventEntity processed = processedEventRepository.save(new ProcessedEventEntity(
                    envelope.eventId(),
                    organizationId,
                    envelope.sourceId(),
                    envelope.eventType(),
                    envelope.idempotencyKey(),
                    payloadJson));
            publisher.publishProcessed(
                    envelopeJson, organizationId, envelope.sourceId(), envelope.eventType());
            log.info("Evento processado org={} eventId={}", organizationId, processed.getEventId());
            return Outcome.PROCESSED;
        } catch (org.springframework.dao.DataIntegrityViolationException concurrentDuplicate) {
            // Corrida entre instancias: a constraint UNIQUE decide (DUPLICATE).
            log.info("Evento duplicado (constraint) org={} eventId={}", organizationId, envelope.eventId());
            return Outcome.DUPLICATE;
        } catch (RuntimeException datastoreOrBrokerFailure) {
            // Persistencia/publicacao falhou de forma transitória: retry/DLQ.
            throw new RetryableProcessingException(
                    "Falha transitória ao processar evento " + envelope.eventId(), datastoreOrBrokerFailure);
        }
    }

    private String writePayload(java.util.Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception serializationFailure) {
            throw new IllegalStateException("Falha ao serializar payload processado", serializationFailure);
        }
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
