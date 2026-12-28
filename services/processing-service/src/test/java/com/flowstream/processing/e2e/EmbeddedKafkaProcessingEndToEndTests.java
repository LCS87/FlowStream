package com.flowstream.processing.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.InconsistencyEntity;
import com.flowstream.processing.repository.DlqMessageRepository;
import com.flowstream.processing.repository.InconsistencyRepository;
import com.flowstream.processing.repository.ProcessedEventRepository;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;

/**
 * Fase 4 (verificacao padrao, sem Docker): consumers do topico raw com broker
 * Kafka real em JVM processam o envelope canonico, publicam em
 * flowstream.events.processed e NAO duplicam efeitos em reenvio (at-least-once
 * + idempotencia); envelope invalido gera inconsistency + DLQ persistida
 * para replay.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:phase4embedded;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.idempotency.redis-enabled=false",
        "flowstream.topics.auto-create=false",
        "spring.kafka.consumer.group-id=phase4-e2e"
})
@EmbeddedKafka(kraft = true, topics = {
        "flowstream.events.raw",
        "flowstream.events.processed",
        "flowstream.events.retry.1m",
        "flowstream.events.retry.5m",
        "flowstream.events.dlq"
})
class EmbeddedKafkaProcessingEndToEndTests {

    private static final String ORG = "org-alpha";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private InconsistencyRepository inconsistencyRepository;

    @Autowired
    private DlqMessageRepository dlqMessageRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Test
    void consumedEventIsProcessedPublishedAndDeduplicatedOnRedelivery() throws Exception {
        String envelopeJson = mapper.writeValueAsString(Map.of(
                "eventId", "event-e2e",
                "eventType", "ORDER_CREATED",
                "schemaVersion", "1.0",
                "organizationId", ORG,
                "sourceId", "src_erp",
                "idempotencyKey", "e2e-key",
                "payload", Map.of("externalId", "98765", "currency", "BRL")));

        kafkaTemplate.send(rawRecord(envelopeJson, ORG)).get();

        KafkaConsumer<String, String> consumer = consumer();
        try {
            consumer.subscribe(List.of("flowstream.events.processed"));
            ConsumerRecord<String, String> processed = Awaitility.await()
                    .atMost(Duration.ofSeconds(60))
                    .pollInterval(Duration.ofMillis(400))
                    .until(() -> pollOnce(consumer),
                            record -> record != null && record.value().contains("event-e2e"));
            assertThat(processed.headers().lastHeader("x-organization-id")).isNotNull();

            Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                    processedEventRepository.findByOrganizationIdAndEventId(ORG, "event-e2e").isPresent());

            // Reentrega (at-least-once): mesmo envelope nao duplica efeito.
            kafkaTemplate.send(rawRecord(envelopeJson, ORG)).get();
            for (int sample = 0; sample < 6; sample++) {
                Thread.sleep(500);
                assertThat(processedEventRepository.count()).isEqualTo(1);
            }

            // Envelope permanente invalido (sem eventId): inconsistency + DLQ.
            String invalid = mapper.writeValueAsString(Map.of(
                    "eventType", "ORDER_CREATED",
                    "organizationId", ORG,
                    "sourceId", "src_erp",
                    "idempotencyKey", "e2e-invalid",
                    "payload", Map.of("externalId", "1")));
            kafkaTemplate.send(rawRecord(invalid, ORG)).get();

            Awaitility.await().atMost(Duration.ofSeconds(60)).until(() ->
                    inconsistencyRepository.count() == 1);
            Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                    dlqMessageRepository.count() == 1);
            InconsistencyEntity inconsistency = inconsistencyRepository.findAll().get(0);
            assertThat(inconsistency.getCode()).isEqualTo("MISSING_EVENT_ID");
            assertThat(inconsistency.getOrganizationId()).isEqualTo(ORG);
        } finally {
            consumer.close();
        }
    }

    private ProducerRecord<String, String> rawRecord(String value, String organizationId) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>("flowstream.events.raw", organizationId + ":src_erp", value);
        record.headers().add("x-organization-id", organizationId.getBytes());
        return record;
    }

    private KafkaConsumer<String, String> consumer() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "phase4-verifier");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        return new KafkaConsumer<>(props);
    }

    private ConsumerRecord<String, String> pollOnce(KafkaConsumer<String, String> consumer) {
        var records = consumer.poll(Duration.ofMillis(800));
        for (var record : records) {
            return record;
        }
        return null;
    }
}
