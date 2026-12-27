package com.flowstream.integration.service;

import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.repository.OutboxEventRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Relay do Transactional Outbox: busca linhas PENDING com FOR UPDATE SKIP
 * LOCKED, publica o envelope no Kafka (headers de tracing/correlacao) e marca
 * SENT + PUBLISHED no mesmo escopo. Falha de publish deixa a linha PENDING
 * (nova tentativa no proximo ciclo, com contador de tentativas).
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    public static final String HEADER_CORRELATION_ID = "x-correlation-id";
    public static final String HEADER_ORGANIZATION_ID = "x-organization-id";
    public static final String HEADER_EVENT_TYPE = "x-event-type";
    public static final String HEADER_SCHEMA_VERSION = "x-schema-version";
    public static final String HEADER_RETRY_COUNT = "x-retry-count";

    private final OutboxEventRepository outboxEventRepository;
    private final com.flowstream.integration.repository.ReceivedEventRepository receivedEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${flowstream.outbox.batch-size:50}")
    private int batchSize;

    private final boolean relayEnabled;
    private final boolean lockingEnabled;

    public OutboxRelay(
            OutboxEventRepository outboxEventRepository,
            com.flowstream.integration.repository.ReceivedEventRepository receivedEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${flowstream.outbox.relay-enabled:true}") boolean relayEnabled,
            @Value("${flowstream.outbox.locking-enabled:true}") boolean lockingEnabled) {
        this.outboxEventRepository = outboxEventRepository;
        this.receivedEventRepository = receivedEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.relayEnabled = relayEnabled;
        this.lockingEnabled = lockingEnabled;
    }

    @Scheduled(fixedDelayString = "${flowstream.outbox.poll-interval-ms:1000}")
    public void poll() {
        if (!relayEnabled) {
            return;
        }
        relayOnce(batchSize);
    }

    @Transactional
    public int relayOnce(int limit) {
        List<OutboxEventEntity> pending = lockingEnabled
                ? outboxEventRepository.findPendingForUpdate(limit)
                : bounded(outboxEventRepository.findFirst50ByStatusOrderByCreatedAtAsc(
                        OutboxEventEntity.Status.PENDING), limit);
        int sent = 0;
        for (OutboxEventEntity outbox : pending) {
            outbox.registerAttempt();
            publish(outbox);
            outbox.markSent();
            outboxEventRepository.save(outbox);
            receivedEventRepository.findById(outbox.getAggregateId())
                    .ifPresent(event -> {
                        event.markPublished();
                        receivedEventRepository.save(event);
                    });
            sent++;
        }
        if (sent > 0) {
            log.info("Outbox relay publicou {} evento(s) no Kafka", sent);
        }
        return sent;
    }

    private List<OutboxEventEntity> bounded(List<OutboxEventEntity> list, int limit) {
        return list.size() <= limit ? list : list.subList(0, limit);
    }

    private void publish(OutboxEventEntity outbox) {
        try {
            // Falha de publish propaga excecao ANTES do markSent: a linha
            // permanece PENDING e sera reenviada no proximo ciclo.
            kafkaTemplate.send(toRecord(outbox)).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao publicar outbox no Kafka", e);
        }
    }

    private ProducerRecord<String, String> toRecord(OutboxEventEntity outbox) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(outbox.getTopic(), outbox.getPartitionKey(), outbox.getPayload());
    record.headers()
                .add(HEADER_CORRELATION_ID, nullableBytes(outbox.getCorrelationId()))
                .add(HEADER_ORGANIZATION_ID, nullableBytes(outbox.getOrganizationId()))
                .add(HEADER_EVENT_TYPE, nullableBytes(outbox.getEventType()))
                .add(HEADER_SCHEMA_VERSION, nullableBytes(outbox.getSchemaVersion()))
                .add(HEADER_RETRY_COUNT, "0".getBytes(StandardCharsets.UTF_8));
        return record;
    }

    private static byte[] nullableBytes(String value) {
        return value == null ? null : value.getBytes(StandardCharsets.UTF_8);
    }
}
