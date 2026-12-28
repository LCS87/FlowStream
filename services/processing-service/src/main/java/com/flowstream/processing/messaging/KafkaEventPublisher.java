package com.flowstream.processing.messaging;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Publicacao centralizada com headers de contrato (org/evento/retry). */
@Component
public class KafkaEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishProcessed(String envelopeJson, String organizationId, String sourceId, String eventType) {
        kafkaTemplate.send(record(Topics.PROCESSED, organizationId, sourceId, envelopeJson,
                organizationId, eventType, null));
    }

    public void publishRetry(String topic, String payload, String organizationId, String sourceId, String eventType,
            int retryCount) {
        kafkaTemplate.send(record(topic, organizationId, sourceId, payload,
                organizationId, eventType, retryCount));
    }

    public void publishDlq(String payload, String organizationId, String sourceId, String eventType,
            int retryCount) {
        kafkaTemplate.send(record(Topics.DLQ, organizationId, sourceId, payload,
                organizationId, eventType, retryCount));
    }

    private ProducerRecord<String, String> record(String topic, String organizationId, String sourceId,
            String payload, String headerOrg, String headerEventType, Integer retryCount) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(topic, "%s:%s".formatted(organizationId, sourceId), payload);
        record.headers()
                .add("x-organization-id", bytes(headerOrg))
                .add("x-event-type", bytes(headerEventType));
        if (retryCount != null) {
            record.headers().add("x-retry-count", String.valueOf(retryCount).getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    private static byte[] bytes(String value) {
        return value == null ? null : value.getBytes(StandardCharsets.UTF_8);
    }
}
