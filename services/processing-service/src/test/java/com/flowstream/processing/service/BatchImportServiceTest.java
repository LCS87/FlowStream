package com.flowstream.processing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.BatchJobEntity;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.repository.AuditLogRepository;
import com.flowstream.processing.repository.BatchJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BatchImportServiceTest {

    private BatchJobRepository batchJobRepository;
    private AuditLogRepository auditRepository;
    private EventProcessor eventProcessor;
    private BatchImportService service;

    @BeforeEach
    void setUp() {
        batchJobRepository = mock(BatchJobRepository.class);
        auditRepository = mock(AuditLogRepository.class);
        eventProcessor = mock(EventProcessor.class);
        service = new BatchImportService(
                batchJobRepository, auditRepository, eventProcessor, new ObjectMapper());
        when(batchJobRepository.save(any(BatchJobEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void csvLinesAreClassifiedProcessedInconsistentAndSkipped() {
        when(eventProcessor.process(any(String.class), any(EventEnvelope.class)))
                .thenReturn(EventProcessor.Outcome.PROCESSED);

        BatchJobEntity job = service.importCsv("org-a", "user-1", "orders.csv",
                "98765,1490.50,BRL\n98766,10.00,USD\n98767,20.00\n");

        assertThat(job.getTotalRead()).isEqualTo(3);
        assertThat(job.getTotalProcessed()).isEqualTo(3);
        assertThat(job.getTotalInconsistent()).isEqualTo(0);
        assertThat(job.getStatus()).isEqualTo("COMPLETED");
        verify(auditRepository).save(any());
    }

    @Test
    void malformedLinesAreSkippedAndFailuresCountAsInconsistent() {
        when(eventProcessor.process(any(String.class), any(EventEnvelope.class)))
                .thenThrow(new RetryableProcessingException("transient", null));

        BatchJobEntity job = service.importCsv("org-a", "user-1", "bad.csv",
                "onlyonecolumn\n98765,10.00\n");

        assertThat(job.getTotalRead()).isEqualTo(2);
        assertThat(job.getTotalSkipped()).isEqualTo(1);
        assertThat(job.getTotalInconsistent()).isEqualTo(1);
    }

    @Test
    void duplicatesAreCountedAsSkippedWithoutNewProcessedRows() {
        when(eventProcessor.process(any(String.class), any(EventEnvelope.class)))
                .thenReturn(EventProcessor.Outcome.DUPLICATE);

        BatchJobEntity job = service.importCsv("org-a", "user-1", "orders.csv", "98765,10.00\n");

        assertThat(job.getTotalSkipped()).isEqualTo(1);
        assertThat(job.getTotalProcessed()).isEqualTo(0);
    }

    @Test
    void auditRecordsBatchSummary() {
        when(eventProcessor.process(any(String.class), any(EventEnvelope.class)))
                .thenReturn(EventProcessor.Outcome.PROCESSED);

        service.importCsv("org-a", "user-1", "orders.csv", "98765,10.00\n");

        verify(auditRepository).save(any(com.flowstream.processing.domain.AuditLogEntity.class));
        org.mockito.Mockito.verify(eventProcessor, org.mockito.Mockito.times(1))
                .process(org.mockito.ArgumentMatchers.contains("CSV_RECORD"), any(EventEnvelope.class));
    }
}
