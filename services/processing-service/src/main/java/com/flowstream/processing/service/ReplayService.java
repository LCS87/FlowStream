package com.flowstream.processing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.AuditLogEntity;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.domain.error.NotFoundException;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.repository.AuditLogRepository;
import com.flowstream.processing.repository.DlqMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reprocessamento auditado de mensagem da DLQ dentro do tenant do token. */
@Service
public class ReplayService {

    private final DlqMessageRepository dlqMessageRepository;
    private final AuditLogRepository auditLogRepository;
    private final EventProcessor eventProcessor;
    private final ObjectMapper objectMapper;

    public ReplayService(
            DlqMessageRepository dlqMessageRepository,
            AuditLogRepository auditLogRepository,
            EventProcessor eventProcessor,
            ObjectMapper objectMapper) {
        this.dlqMessageRepository = dlqMessageRepository;
        this.auditLogRepository = auditLogRepository;
        this.eventProcessor = eventProcessor;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public String replay(String organizationId, String actor, String messageId) {
        DlqMessageEntity message = dlqMessageRepository
                .findByIdAndOrganizationId(messageId, organizationId)
                .orElseThrow(() -> new NotFoundException("DlqMessage", messageId));

        EventEnvelope envelope = parse(message.getPayload());
        eventProcessor.process(message.getPayload(), envelope);
        message.markRequeued();
        dlqMessageRepository.save(message);

        auditLogRepository.save(new AuditLogEntity(
                organizationId, actor, "DLQ_REPLAYED", "DlqMessage", message.getId(),
                "eventId=%s;topic=%s".formatted(message.getEventId(), message.getTopic())));
        return message.getStatus().name();
    }

    private EventEnvelope parse(String payload) {
        try {
            return objectMapper.readValue(payload, EventEnvelope.class);
        } catch (Exception invalid) {
            return null;
        }
    }
}
