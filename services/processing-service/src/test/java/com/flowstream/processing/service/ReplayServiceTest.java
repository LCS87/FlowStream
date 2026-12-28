package com.flowstream.processing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.AuditLogEntity;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.domain.error.NotFoundException;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.repository.AuditLogRepository;
import com.flowstream.processing.repository.DlqMessageRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ReplayServiceTest {

    private DlqMessageRepository dlqRepository;
    private AuditLogRepository auditRepository;
    private EventProcessor eventProcessor;
    private ReplayService service;

    @BeforeEach
    void setUp() {
        dlqRepository = mock(DlqMessageRepository.class);
        auditRepository = mock(AuditLogRepository.class);
        eventProcessor = mock(EventProcessor.class);
        service = new ReplayService(dlqRepository, auditRepository, eventProcessor, new ObjectMapper());
    }

    private DlqMessageEntity message(String org) {
        String payload = """
                {"eventId":"event-1","eventType":"ORDER_CREATED","schemaVersion":"1.0",
                 "organizationId":"%s","sourceId":"src_erp","idempotencyKey":"k-1",
                 "payload":{"externalId":"98765"}}
                """.formatted(org);
        return new DlqMessageEntity(org, "event-1", "flowstream.events.dlq", payload,
                "Envelope canonico invalido", 3);
    }

    @Test
    void replayReprocessesPayloadMarksRequeuedAndAudits() {
        DlqMessageEntity entity = message("org-a");
        when(dlqRepository.findByIdAndOrganizationId("msg-1", "org-a")).thenReturn(Optional.of(entity));

        String status = service.replay("org-a", "user-1", "msg-1");

        assertThat(status).isEqualTo("REQUEUED");
        assertThat(entity.getStatus()).isEqualTo(DlqMessageEntity.Status.REQUEUED);
        verify(eventProcessor).process(org.mockito.ArgumentMatchers.eq(entity.getPayload()), any());
        verify(dlqRepository).save(entity);
        ArgumentCaptor<AuditLogEntity> audit = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditRepository).save(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("DLQ_REPLAYED");
        assertThat(audit.getValue().getOrganizationId()).isEqualTo("org-a");
        assertThat(audit.getValue().getActor()).isEqualTo("user-1");
    }

    @Test
    void replayOfAnotherTenantIsNotFound() {
        when(dlqRepository.findByIdAndOrganizationId("msg-1", "org-beta")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replay("org-beta", "user-1", "msg-1"))
                .isInstanceOf(NotFoundException.class);
    }
}
