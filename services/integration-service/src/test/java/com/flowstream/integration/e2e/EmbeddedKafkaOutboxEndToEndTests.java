package com.flowstream.integration.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.repository.OutboxEventRepository;
import com.flowstream.integration.repository.ReceivedEventRepository;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

/**
 * Criterio de pronto da Fase 3 (verificacao padrao, sem Docker): evento
 * aceito com 202 chega ao Kafka pelo relay do Outbox, com envelope canonico
 * e headers de contrato, evoluindo para PUBLISHED/SENT. Usa broker Kafka
 * real em JVM (EmbeddedKafka KRaft). A variante com PostgreSQL+Kafka reais
 * via Testcontainers existe em IngestionToKafkaEndToEndTests (execucao
 * explicita: -Dflowstream.e2e=true).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:phase3embedded;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.outbox.relay-enabled=true",
        "flowstream.outbox.locking-enabled=false",
        "flowstream.outbox.poll-interval-ms=200",
        "flowstream.outbox.batch-size=10",
        "flowstream.topics.auto-create=false"
})
@AutoConfigureMockMvc
@EmbeddedKafka(kraft = true, topics = {"flowstream.events.raw"})
class EmbeddedKafkaOutboxEndToEndTests {

    private static final String ORG_A = "org-alpha";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReceivedEventRepository receivedEventRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @org.springframework.beans.factory.annotation.Value("${spring.kafka.bootstrap-servers}")
    private String kafkaBootstrapServers;

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void acceptedEventReachesKafkaTopicWithEnvelopeAndHeaders() throws Exception {
        String bootstrap = kafkaBootstrapServers;

        String response = mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/events")
                        .with(operatorToken())
                        .header("Idempotency-Key", "embedded-key-1")
                        .header("X-Correlation-Id", "corr-embedded-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"eventType":"ORDER_CREATED","schemaVersion":"1.0","sourceId":"src_erp","payload":{"externalId":"98765","amount":1490.50,"currency":"BRL"}}
                                """))
                .andExpect(MockMvcResultMatchers.status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        JsonNode body = mapper.readTree(response);
        String eventId = body.get("eventId").asText();
        assertThat(eventId).isNotBlank();

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps(bootstrap));
        try {
            consumer.subscribe(List.of("flowstream.events.raw"));
            ConsumerRecord<String, String> received = Awaitility.await()
                    .atMost(Duration.ofSeconds(60))
                    .pollInterval(Duration.ofMillis(400))
                    .until(() -> pollOnce(consumer),
                            record -> record != null && record.value().contains(eventId));

            JsonNode envelope = mapper.readTree(received.value());
            assertThat(envelope.get("eventId").asText()).isEqualTo(eventId);
            assertThat(envelope.get("eventType").asText()).isEqualTo("ORDER_CREATED");
            assertThat(envelope.get("organizationId").asText()).isEqualTo(ORG_A);
            assertThat(envelope.get("sourceId").asText()).isEqualTo("src_erp");
            assertThat(envelope.get("idempotencyKey").asText()).isEqualTo("embedded-key-1");
            assertThat(envelope.get("correlationId").asText()).isEqualTo("corr-embedded-1");
            assertThat(received.key()).isEqualTo(ORG_A + ":src_erp");
            assertThat(new String(received.headers().lastHeader("x-organization-id").value()))
                    .isEqualTo(ORG_A);
            assertThat(new String(received.headers().lastHeader("x-event-type").value()))
                    .isEqualTo("ORDER_CREATED");
            assertThat(received.headers().lastHeader("x-retry-count")).isNotNull();

            Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                    outboxEventRepository.findByAggregateId(eventId)
                            .map(outbox -> outbox.getStatus() == OutboxEventEntity.Status.SENT)
                            .orElse(false));
            Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                    receivedEventRepository.findById(eventId)
                            .map(event -> event.getStatus()
                                    == com.flowstream.integration.domain.ReceivedEventEntity.Status.PUBLISHED)
                            .orElse(false));
        } finally {
            consumer.close();
        }
    }

    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor operatorToken() {
        return jwt().jwt(builder -> builder
                        .subject("user-1")
                        .claim("organization_id", ORG_A)
                        .claim("roles", List.of("OPERATOR")))
                .authorities(List.of((GrantedAuthority) new SimpleGrantedAuthority("ROLE_OPERATOR")));
    }

    private ConsumerRecord<String, String> pollOnce(KafkaConsumer<String, String> consumer) {
        var records = consumer.poll(Duration.ofMillis(800));
        for (var record : records) {
            return record;
        }
        return null;
    }

    private Map<String, Object> consumerProps(String bootstrap) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "embedded-verifier");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        return (Map) props;
    }
}
