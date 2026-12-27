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
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.DockerClientFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.utility.DockerImageName;

/**
 * Criterio de pronto da Fase 3: evento aceito com 202 chega ao Kafka pelo
 * relay do Outbox (PostgreSQL + Kafka reais via Testcontainers), com headers
 * de contrato e envelope canonico.
 */
@SpringBootTest(properties = {
        "spring.flyway.clean-disabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.outbox.relay-enabled=true",
        "flowstream.outbox.poll-interval-ms=200",
        "flowstream.outbox.batch-size=10",
        "flowstream.topics.auto-create=false"
})
@AutoConfigureMockMvc
class IngestionToKafkaEndToEndTests {

    private static final String ORG_A = "org-alpha";

    static final KafkaContainer KAFKA =
            new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.0"));

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:17-alpine"))
                    .withDatabaseName("flowstream")
                    .withUsername("flowstream")
                    .withPassword("test-password");

    @BeforeAll
    static void startContainersOrSkip() {
        Assumptions.assumeTrue(
                Boolean.getBoolean("flowstream.e2e"),
                "E2E Kafka/Postgres e explicito: rode com -Dflowstream.e2e=true (requer Docker)");
        boolean dockerAvailable;
        try {
            dockerAvailable = DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable unavailable) {
            dockerAvailable = false;
        }
        Assumptions.assumeTrue(dockerAvailable, "Docker indisponivel: E2E Kafka/Postgres pulado");

        KAFKA.start();
        POSTGRES.start();
        System.setProperty("spring.datasource.url", POSTGRES.getJdbcUrl());
        System.setProperty("spring.datasource.username", POSTGRES.getUsername());
        System.setProperty("spring.datasource.password", POSTGRES.getPassword());
        System.setProperty("spring.datasource.driver-class-name", "org.postgresql.Driver");
        System.setProperty("spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReceivedEventRepository receivedEventRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private final JsonMapper mapper = JsonMapper.builder().build();

    private JwtRequestPostProcessor operatorToken() {
        return jwt().jwt(builder -> builder
                        .subject("user-1")
                        .claim("organization_id", ORG_A)
                        .claim("roles", List.of("OPERATOR")))
                .authorities(List.of((GrantedAuthority) new SimpleGrantedAuthority("ROLE_OPERATOR")));
    }

    @Test
    void acceptedEventReachesKafkaTopicWithEnvelopeAndHeaders() throws Exception {
        String response = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .post("/api/v1/events")
                                .with(operatorToken())
                                .header("Idempotency-Key", "e2e-key-1")
                                .header("X-Correlation-Id", "corr-e2e-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"eventType":"ORDER_CREATED","schemaVersion":"1.0","sourceId":"src_erp","payload":{"externalId":"98765","amount":1490.50,"currency":"BRL"}}
                                        """))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        JsonNode body = mapper.readTree(response);
        String eventId = body.get("eventId").asText();
        assertThat(eventId).isNotBlank();

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps());
        try {
            consumer.subscribe(List.of("flowstream.events.raw"));
            ConsumerRecord<String, String> received = Awaitility.await().atMost(Duration.ofSeconds(60))
                    .pollInterval(Duration.ofMillis(500))
                    .until(() -> pollOnce(consumer),
                            record -> record != null && record.value().contains(eventId));

            JsonNode envelope = mapper.readTree(received.value());
            assertThat(envelope.get("eventId").asText()).isEqualTo(eventId);
            assertThat(envelope.get("eventType").asText()).isEqualTo("ORDER_CREATED");
            assertThat(envelope.get("organizationId").asText()).isEqualTo(ORG_A);
            assertThat(envelope.get("sourceId").asText()).isEqualTo("src_erp");
            assertThat(envelope.get("idempotencyKey").asText()).isEqualTo("e2e-key-1");
            assertThat(envelope.get("correlationId").asText()).isEqualTo("corr-e2e-1");
            assertThat(envelope.get("payload").get("currency").asText()).isEqualTo("BRL");
            assertThat(received.key()).isEqualTo(ORG_A + ":src_erp");
            assertThat(new String(received.headers().lastHeader("x-organization-id").value()))
                    .isEqualTo(ORG_A);
            assertThat(new String(received.headers().lastHeader("x-event-type").value()))
                    .isEqualTo("ORDER_CREATED");
            assertThat(received.headers().lastHeader("x-correlation-id")).isNotNull();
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

    private ConsumerRecord<String, String> pollOnce(KafkaConsumer<String, String> consumer) {
        var records = consumer.poll(Duration.ofMillis(1000));
        for (var record : records) {
            return record;
        }
        return null;
    }

    private Map<String, Object> consumerProps() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "e2e-verifier");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        return (Map) props;
    }
}
