package com.flowstream.processing.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.service.EventProcessor;
import com.flowstream.processing.service.RetryRouter;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumers Kafka (mesmo group.id, escalaveis por particao) dos topicos raw e
 * retry. Sucesso persiste/processa; duplicados sao apenas confirmados; falha
 * transitória roteia retry -> DLQ.
 */
@Component
public class EventsListener {

    private static final Logger log = LoggerFactory.getLogger(EventsListener.class);

    private final EventProcessor eventProcessor;
    private final RetryRouter retryRouter;
    private final ObjectMapper objectMapper;

    public EventsListener(EventProcessor eventProcessor, RetryRouter retryRouter, ObjectMapper objectMapper) {
        this.eventProcessor = eventProcessor;
        this.retryRouter = retryRouter;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "flowstream.events.raw", groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${flowstream.listeners.enabled:true}")
    public void onRaw(ConsumerRecord<String, String> record) {
        handle(record, 0);
    }

    @KafkaListener(topics = {"flowstream.events.retry.1m", "flowstream.events.retry.5m"},
            groupId = "${spring.kafka.consumer.group-id}", autoStartup = "${flowstream.listeners.enabled:true}")
    public void onRetry(ConsumerRecord<String, String> record) {
        handle(record, retryCount(record));
    }

    private void handle(ConsumerRecord<String, String> record, int retryCount) {
        String value = record.value();
        EventEnvelope envelope = parse(value);
        try {
            eventProcessor.process(value, envelope);
        } catch (RuntimeException transientFailure) {
            retryRouter.route(value, envelope, retryCount, transientFailure);
        }
    }

    private EventEnvelope parse(String value) {
        try {
            return objectMapper.readValue(value, EventEnvelope.class);
        } catch (Exception invalidJson) {
            log.warn("Payload nao parseavel como envelope canonico");
            return null;
        }
    }

    private static int retryCount(ConsumerRecord<String, String> record) {
        var header = record.headers().lastHeader("x-retry-count");
        if (header == null || header.value() == null) {
            return 0;
        }
        try {
            return Integer.parseInt(new String(header.value(), StandardCharsets.UTF_8));
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }
}
