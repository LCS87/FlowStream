package com.flowstream.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.repository.OutboxEventRepository;
import com.flowstream.integration.repository.ReceivedEventRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fase 3 - ingestao: RBAC, exigencia do Idempotency-Key, resposta 202 e
 * gravacao atomica evento+outbox (nao ha linha de outbox sem evento e vice
 * -versa). Relay e criacao de topicos desligados (sem broker aqui).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:phase3tests;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.outbox.relay-enabled=false",
        "flowstream.topics.auto-create=false"
})
@AutoConfigureMockMvc
@Transactional
class IngestionSecurityAndIdempotencyTests {

    private static final String ORG_A = "org-alpha";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReceivedEventRepository receivedEventRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private JwtRequestPostProcessor token(String organizationId, String... roles) {
        return jwt().jwt(builder -> builder
                        .subject("user-1")
                        .claim("organization_id", organizationId)
                        .claim("roles", List.of(roles)))
                .authorities(java.util.Arrays.stream(roles)
                        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                        .toList());
    }

    @Test
    void unauthenticatedIngestIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"ORDER_CREATED\",\"payload\":{\"x\":1}}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void viewerCannotIngest() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "VIEWER"))
                        .header("Idempotency-Key", "k-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"ORDER_CREATED\",\"payload\":{\"x\":1}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingIdempotencyKeyIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "OPERATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"ORDER_CREATED\",\"payload\":{\"x\":1}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void operatorIngestReturns202AndPersistsEventPlusOutboxAtomically() throws Exception {
        String response = mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "OPERATOR"))
                        .header("Idempotency-Key", "k-3")
                        .header("X-Correlation-Id", "corr-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"eventType":"ORDER_CREATED","schemaVersion":"1.0","sourceId":"src_erp","payload":{"externalId":"98765","amount":1490.50,"currency":"BRL"}}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andReturn().getResponse().getContentAsString();

        String eventId = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("eventId").asText();
        assertThat(eventId).isNotBlank();

        var event = receivedEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getOrganizationId()).isEqualTo(ORG_A);
        assertThat(event.getEventType()).isEqualTo("ORDER_CREATED");
        assertThat(event.getCorrelationId()).isEqualTo("corr-3");

        OutboxEventEntity outbox = outboxEventRepository.findByAggregateId(eventId).orElseThrow();
        assertThat(outbox.getStatus()).isEqualTo(OutboxEventEntity.Status.PENDING);
        assertThat(outbox.getTopic()).isEqualTo("flowstream.events.raw");
        assertThat(outbox.getPayload()).contains(eventId);
        assertThat(outbox.getPayload()).contains("ORDER_CREATED");
        assertThat(outbox.getOrganizationId()).isEqualTo(ORG_A);
    }

    @Test
    void sameIdempotencyKeyReturnsSameEventIdAsDuplicate() throws Exception {
        String body = """
                {"eventType":"ORDER_CREATED","payload":{"externalId":"1"}}
                """;

        String first = mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "INTEGRATION_MANAGER"))
                        .header("Idempotency-Key", "k-dup")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        String second = mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "INTEGRATION_MANAGER"))
                        .header("Idempotency-Key", "k-dup")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.duplicate").value(true))
                .andReturn().getResponse().getContentAsString();

        var mapper = com.fasterxml.jackson.databind.json.JsonMapper.builder().build();
        String firstId = mapper.readTree(first).get("eventId").asText();
        String secondId = mapper.readTree(second).get("eventId").asText();
        assertThat(secondId).isEqualTo(firstId);
        assertThat(receivedEventRepository
                .findByOrganizationIdAndIdempotencyKey(ORG_A, "k-dup")).isPresent();
    }

    @Test
    void invalidPayloadIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(token(ORG_A, "OPERATOR"))
                        .header("Idempotency-Key", "k-invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"\",\"payload\":{}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tenantIsolationOnDeduplication() throws Exception {
        String body = """
                {"eventType":"ORDER_CREATED","payload":{"externalId":"9"}}
                """;
        mockMvc.perform(post("/api/v1/events")
                        .with(token("org-alpha", "OPERATOR"))
                        .header("Idempotency-Key", "k-cross")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/v1/events")
                        .with(token("org-beta", "OPERATOR"))
                        .header("Idempotency-Key", "k-cross")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.duplicate").value(false));

        assertThat(receivedEventRepository.count()).isEqualTo(2);
    }

    private Map<String, Object> unusedKeepImports() {
        return Map.of();
    }
}
