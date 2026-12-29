package com.flowstream.notification.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.notification.service.NotificationService;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {
    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public NotificationListener(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    @KafkaListener(topics = "${flowstream.topics.dlq:flowstream.events.dlq}", groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${flowstream.listeners.enabled:true}")
    public void onDlq(ConsumerRecord<String, String> record) {
        handle(record, "DLQ_EVENT");
    }

    @KafkaListener(topics = "${flowstream.topics.alerts:flowstream.alerts}", groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${flowstream.listeners.enabled:true}")
    public void onAlert(ConsumerRecord<String, String> record) {
        handle(record, "ALERT");
    }

    void handle(ConsumerRecord<String, String> record, String fallbackType) {
        try {
            String value = record.value();
            JsonNode node = objectMapper.readTree(value);
            String org = text(node, "organizationId");
            if (org == null) org = header(record, "x-organization-id");
            if (org == null || org.isBlank()) {
                log.warn("Notificacao ignorada: organizationId ausente topic={} offset={}", record.topic(), record.offset());
                return;
            }
            String eventId = text(node, "eventId");
            String eventType = text(node, "eventType");
            String type = eventType != null && !eventType.isBlank() ? eventType : fallbackType;
            String title = "ALERT".equals(fallbackType) ? "Alerta de plataforma" : "Evento enviado para DLQ";
            String dedupeKey = record.topic() + ":" + record.partition() + ":" + record.offset();
            String message = "topic=" + record.topic() + " key=" + record.key() + " eventType=" + type
                    + (eventId != null ? " eventId=" + eventId : "");
            notificationService.createIfAbsent(org, fallbackType, title, message, dedupeKey, eventId);
        } catch (Exception e) {
            log.error("Falha ao processar notificacao topic={} offset={} erro={}", record.topic(), record.offset(), e.toString());
            throw new RuntimeException(e);
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() || v.asText().isBlank() ? null : v.asText();
    }

    private String header(ConsumerRecord<String, String> record, String name) {
        Header h = record.headers().lastHeader(name);
        if (h == null || h.value() == null) return null;
        return new String(h.value(), StandardCharsets.UTF_8);
    }
}
