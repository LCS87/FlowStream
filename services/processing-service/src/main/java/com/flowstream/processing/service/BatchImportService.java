package com.flowstream.processing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.AuditLogEntity;
import com.flowstream.processing.domain.BatchJobEntity;
import com.flowstream.processing.domain.error.NotFoundException;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.repository.AuditLogRepository;
import com.flowstream.processing.repository.BatchJobRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pipeline de importacao de lotes CSV/JSON: leitura registro a registro com
 * classificacao de resultado (processado / inconsistente / pulado), chave de
 * idempotencia estavel por linha (jobId:linha) e relatorio persistido por
 * execucao. Cada registro entra pelo MESMO caminho do processador de eventos
 * (validacao, dedupe, publicacao processed/DLQ).
 */
@Service
public class BatchImportService {

    private final BatchJobRepository batchJobRepository;
    private final AuditLogRepository auditLogRepository;
    private final EventProcessor eventProcessor;
    private final ObjectMapper objectMapper;

    public BatchImportService(
            BatchJobRepository batchJobRepository,
            AuditLogRepository auditLogRepository,
            EventProcessor eventProcessor,
            ObjectMapper objectMapper) {
        this.batchJobRepository = batchJobRepository;
        this.auditLogRepository = auditLogRepository;
        this.eventProcessor = eventProcessor;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    @Transactional
    public BatchJobEntity importCsv(String organizationId, String actor, String fileName, String content) {
        String jobId = UUID.randomUUID().toString();
        List<String> lines = content == null || content.isBlank()
                ? List.of()
                : content.lines().map(String::trim).filter(line -> !line.isEmpty()).toList();

        int processed = 0;
        int inconsistent = 0;
        int skipped = 0;

        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            Map<String, Object> payload = parseCsvLine(line);
            if (payload == null) {
                skipped++;
                continue;
            }
            EventEnvelope envelope = new EventEnvelope(
                    UUID.randomUUID().toString(),
                    "CSV_RECORD",
                    "1.0",
                    organizationId,
                    fileName,
                    "%s:%d".formatted(jobId, index),
                    Instant.now(),
                    Instant.now(),
                    jobId,
                    payload);
            String envelopeJson = writeJson(envelope);
            EventProcessor.Outcome outcome = safeProcess(envelopeJson, envelope);
            switch (outcome) {
                case PROCESSED -> processed++;
                case INCONSISTENT -> inconsistent++;
                case DUPLICATE -> skipped++;
            }
        }

        BatchJobEntity job = new BatchJobEntity(
                organizationId, fileName, lines.size(), processed, inconsistent, skipped);
        BatchJobEntity saved = batchJobRepository.save(job);
        auditLogRepository.save(new AuditLogEntity(
                organizationId, actor, "BATCH_IMPORTED", "BatchJob", saved.getId(),
                "file=%s;read=%d;processed=%d;inconsistent=%d;skipped=%d"
                        .formatted(fileName, lines.size(), processed, inconsistent, skipped)));
        return saved;
    }

    @Transactional(readOnly = true)
    public BatchJobEntity find(String organizationId, String jobId) {
        return batchJobRepository
                .findByIdAndOrganizationId(jobId, organizationId)
                .orElseThrow(() -> new NotFoundException("BatchJob", jobId));
    }

    private EventProcessor.Outcome safeProcess(String envelopeJson, EventEnvelope envelope) {
        try {
            return eventProcessor.process(envelopeJson, envelope);
        } catch (RuntimeException transientFailure) {
            // Em lote, falha transitória do registro conta como inconsistencia
            // do lote (o pipeline continua); o caminho de eventos cuida do retry.
            return EventProcessor.Outcome.INCONSISTENT;
        }
    }

    private Map<String, Object> parseCsvLine(String line) {
        String[] columns = line.split(",", -1);
        if (columns.length < 2) {
            return null;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("externalId", columns[0].trim());
        payload.put("amount", columns[1].trim());
        if (columns.length > 2) {
            payload.put("currency", columns[2].trim());
        }
        return payload;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao serializar envelope do lote", e);
        }
    }
}
