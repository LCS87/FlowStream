package com.flowstream.processing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.messaging.KafkaEventPublisher;
import com.flowstream.processing.messaging.Topics;
import com.flowstream.processing.repository.DlqMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Politica de retry escalonado: falha transitória publica em
 * retry.1m (1a tentativa) e retry.5m (2a); a partir da 3a vai para a DLQ,
 * com a mensagem persistida para consulta e reprocessamento auditado.
 */
@Service
public class RetryRouter {

    private static final Logger log = LoggerFactory.getLogger(RetryRouter.class);

    private final KafkaEventPublisher publisher;
    private final DlqMessageRepository dlqMessageRepository;
    private final ObjectMapper objectMapper;

    public RetryRouter(KafkaEventPublisher publisher, DlqMessageRepository dlqMessageRepository,
            ObjectMapper objectMapper) {
        this.publisher = publisher;
        this.dlqMessageRepository = dlqMessageRepository;
        this.objectMapper = objectMapper;
    }

    public void route(String envelopeJson, EventEnvelope envelope, int currentRetryCount, Throwable cause) {
        int nextCount = currentRetryCount + 1;
        String organizationId = envelope == null || envelope.organizationId() == null
                ? "-" : envelope.organizationId();
        String sourceId = envelope == null || envelope.sourceId() == null ? "-" : envelope.sourceId();
        String eventType = envelope == null || envelope.eventType() == null ? "-" : envelope.eventType();

        if (nextCount >= 3) {
            publisher.publishDlq(envelopeJson, organizationId, sourceId, eventType, nextCount);
            DlqMessageEntity message = new DlqMessageEntity(
                    organizationId,
                    envelope == null ? null : envelope.eventId(),
                    Topics.DLQ,
                    envelopeJson,
                    cause == null ? "unknown" : cause.getMessage(),
                    nextCount);
            dlqMessageRepository.save(message);
            log.warn("Evento enviado para DLQ org={} retryCount={}", organizationId, nextCount);
            return;
        }

        String topic = nextCount == 1 ? Topics.RETRY_1M : Topics.RETRY_5M;
        publisher.publishRetry(topic, envelopeJson, organizationId, sourceId, eventType, nextCount);
        log.info("Evento roteado para retry org={} topic={} retryCount={}", organizationId, topic, nextCount);
    }
}
