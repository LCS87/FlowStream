package com.flowstream.processing.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.domain.InconsistencyEntity;
import com.flowstream.processing.domain.ProcessedEventEntity;
import com.flowstream.processing.repository.AuditLogRepository;
import com.flowstream.processing.repository.DlqMessageRepository;
import com.flowstream.processing.repository.InconsistencyRepository;
import com.flowstream.processing.repository.ProcessedEventRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
 * Fase 4 - borda REST: RBAC (replay ADMIN/OPERATOR), status do evento,
 * listagens tenant-scoped e importacao de lote com classificacao de
 * resultados. Listeners Kafka desligados (sem broker aqui).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:phase4tests;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.idempotency.redis-enabled=false",
        "flowstream.listeners.enabled=false",
        "flowstream.topics.auto-create=false"
})
@AutoConfigureMockMvc
@Transactional
class ProcessingSecurityAndTenantTests {

    private static final String ORG_A = "org-alpha";
    private static final String ORG_B = "org-beta";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private InconsistencyRepository inconsistencyRepository;

    @Autowired
    private DlqMessageRepository dlqMessageRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @BeforeEach
    void seed() {
        processedEventRepository.save(new ProcessedEventEntity(
                "event-ok", ORG_A, "src_erp", "ORDER_CREATED", "k-ok", "{}"));
        processedEventRepository.save(new ProcessedEventEntity(
                "event-other", ORG_B, "src_erp", "ORDER_CREATED", "k-other", "{}"));
        inconsistencyRepository.save(new InconsistencyEntity(
                ORG_A, "event-bad", "EMPTY_PAYLOAD", "payload vazio", "{}"));
        inconsistencyRepository.save(new InconsistencyEntity(
                ORG_B, "event-bad-b", "EMPTY_PAYLOAD", "payload vazio", "{}"));
    }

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
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/dlq")).andExpect(status().isUnauthorized());
    }

    @Test
    void viewerCannotReplayDlq() throws Exception {
        mockMvc.perform(post("/api/v1/dlq/msg-x/replay").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void eventStatusIsTenantScopedAndExplicit() throws Exception {
        mockMvc.perform(get("/api/v1/events/event-ok").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"));

        mockMvc.perform(get("/api/v1/events/event-bad").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INCONSISTENT"));

        // Evento de outra organizacao nao existe para este tenant (404).
        mockMvc.perform(get("/api/v1/events/event-other").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void inconsistenciesListOnlyOwnTenant() throws Exception {
        mockMvc.perform(get("/api/v1/inconsistencies").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.organizationId=='org-alpha')]").exists())
                .andExpect(jsonPath("$.content[?(@.organizationId=='org-beta')]").doesNotExist());
    }

    @Test
    void operatorImportsCsvBatchWithClassifiedOutcomes() throws Exception {
        mockMvc.perform(post("/api/v1/batches")
                        .with(token(ORG_A, "OPERATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fileName":"orders.csv","content":"98765,1490.50,BRL\\n98766,10.00,USD\\nsomenteumacoluna\\n"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.totalRead").value(3))
                .andExpect(jsonPath("$.totalProcessed").value(2))
                .andExpect(jsonPath("$.totalSkipped").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertThat(processedEventRepository.count()).isEqualTo(4); // seed (2) + registros validos do lote (2)
        assertThat(auditLogRepository.count()).isEqualTo(1);
        assertThat(auditLogRepository.findAll().get(0).getAction()).isEqualTo("BATCH_IMPORTED");
    }

    @Test
    void replayProcessesDlqMessageMarksRequeuedAndAudits() throws Exception {
        String payload = """
                {"eventId":"event-replay","eventType":"ORDER_CREATED","schemaVersion":"1.0",
                 "organizationId":"%s","sourceId":"src_erp","idempotencyKey":"k-replay",
                 "payload":{"externalId":"98765"}}
                """.formatted(ORG_A);
        DlqMessageEntity message = dlqMessageRepository.save(
                new DlqMessageEntity(ORG_A, "event-replay", "flowstream.events.dlq", payload,
                        "Envelope canonico invalido", 3));

        mockMvc.perform(post("/api/v1/dlq/{id}/replay", message.getId())
                        .with(token(ORG_A, "OPERATOR")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("REQUEUED"));

        assertThat(message.getStatus()).isEqualTo(DlqMessageEntity.Status.REQUEUED);
        assertThat(auditLogRepository.findAll().get(0).getAction()).isEqualTo("DLQ_REPLAYED");
        mockMvc.perform(get("/api/v1/events/event-replay").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"));
    }

    @Test
    void batchOfAnotherTenantIsNotVisible() throws Exception {
        String response = mockMvc.perform(post("/api/v1/batches")
                        .with(token(ORG_A, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fileName\":\"orders.csv\",\"content\":\"98765,10.00\"}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String jobId = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("jobId").asText();

        mockMvc.perform(get("/api/v1/batches/{jobId}", jobId).with(token(ORG_B, "ADMIN")))
                .andExpect(status().isNotFound());
    }
}
