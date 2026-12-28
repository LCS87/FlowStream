package com.flowstream.processing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.messaging.KafkaEventPublisher;
import com.flowstream.processing.repository.DlqMessageRepository;
import com.flowstream.processing.repository.InconsistencyRepository;
import com.flowstream.processing.repository.ProcessedEventRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class EventProcessorTest {

    private static final String ORG = "org-a";

    private ProcessedEventRepository processedRepository;
    private InconsistencyRepository inconsistencyRepository;
    private DlqMessageRepository dlqRepository;
    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private KafkaEventPublisher publisher;
    private EventProcessor processor;

    @BeforeEach
    void setUp() {
        processedRepository = mock(ProcessedEventRepository.class);
        inconsistencyRepository = mock(InconsistencyRepository.class);
        dlqRepository = mock(DlqMessageRepository.class);
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        publisher = mock(KafkaEventPublisher.class);
        IdempotencyService idempotency = new IdempotencyService(redisTemplate, false, 60);
        processor = new EventProcessor(
                processedRepository, inconsistencyRepository, dlqRepository, idempotency, publisher,
                new ObjectMapper());
    }

    private EventEnvelope envelope(String eventId, String idempotencyKey) {
        return new EventEnvelope(
                eventId, "ORDER_CREATED", "1.0", ORG, "src_erp", idempotencyKey,
                Instant.now(), Instant.now(), "corr-1", Map.of("externalId", "98765"));
    }

    @Test
    void validEnvelopeIsPersistedAndPublishedAsProcessed() {
        when(processedRepository.findByOrganizationIdAndIdempotencyKey(ORG, "k-1"))
                .thenReturn(Optional.empty());
        when(processedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var outcome = processor.process("{}", envelope("event-1", "k-1"));

        assertThat(outcome).isEqualTo(EventProcessor.Outcome.PROCESSED);
        verify(processedRepository).save(any());
        verify(publisher).publishProcessed(eq("{}"), eq(ORG), eq("src_erp"), eq("ORDER_CREATED"));
        verify(dlqRepository, never()).save(any());
    }

    @Test
    void duplicateDetectedByDurableStoreSkipsProcessing() {
        when(processedRepository.findByOrganizationIdAndIdempotencyKey(ORG, "k-1"))
                .thenReturn(Optional.of(new com.flowstream.processing.domain.ProcessedEventEntity(
                        "event-1", ORG, "src_erp", "ORDER_CREATED", "k-1", "{}")));

        var outcome = processor.process("{}", envelope("event-2", "k-1"));

        assertThat(outcome).isEqualTo(EventProcessor.Outcome.DUPLICATE);
        verify(processedRepository, never()).save(any());
        verify(publisher, org.mockito.Mockito.never()).publishProcessed(anyString(), anyString(), anyString(),
                anyString());
    }

    @Test
    void redisFastPathDetectsDuplicateWhenEnabled() {
        IdempotencyService redisEnabled =
                new IdempotencyService(redisTemplate, true, 60);
        EventProcessor redisProcessor = new EventProcessor(
                processedRepository, inconsistencyRepository, dlqRepository, redisEnabled, publisher,
                new ObjectMapper());
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class)))
                .thenReturn(false);

        var outcome = redisProcessor.process("{}", envelope("event-3", "k-3"));

        assertThat(outcome).isEqualTo(EventProcessor.Outcome.DUPLICATE);
        verify(processedRepository, never()).save(any());
    }

    @Test
    void invalidEnvelopeRegistersInconsistencyAndDlq() {
        EventEnvelope invalid = new EventEnvelope(
                null, "ORDER_CREATED", "1.0", ORG, "src_erp", "k-9",
                Instant.now(), Instant.now(), null, Map.of());

        var outcome = processor.process("{}", invalid);

        assertThat(outcome).isEqualTo(EventProcessor.Outcome.INCONSISTENT);
        ArgumentCaptor<com.flowstream.processing.domain.InconsistencyEntity> inconsistency =
                ArgumentCaptor.forClass(com.flowstream.processing.domain.InconsistencyEntity.class);
        verify(inconsistencyRepository).save(inconsistency.capture());
        assertThat(inconsistency.getValue().getCode()).isEqualTo("MISSING_EVENT_ID");
        assertThat(inconsistency.getValue().getOrganizationId()).isEqualTo(ORG);
        ArgumentCaptor<com.flowstream.processing.domain.DlqMessageEntity> dlq =
                ArgumentCaptor.forClass(com.flowstream.processing.domain.DlqMessageEntity.class);
        verify(dlqRepository).save(dlq.capture());
        assertThat(dlq.getValue().getTopic()).isEqualTo("flowstream.events.dlq");
        verify(publisher).publishDlq(eq("{}"), eq(ORG), eq("src_erp"), eq("ORDER_CREATED"), eq(0));
        verify(processedRepository, never()).save(any());
    }

    @Test
    void transientPersistenceFailureBecomesRetryable() {
        when(processedRepository.findByOrganizationIdAndIdempotencyKey(ORG, "k-4"))
                .thenReturn(Optional.empty());
        when(processedRepository.save(any()))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> processor.process("{}", envelope("event-4", "k-4")))
                .isInstanceOf(RetryableProcessingException.class);
        verify(publisher, never()).publishProcessed(anyString(), anyString(), anyString(), anyString());
    }
}
