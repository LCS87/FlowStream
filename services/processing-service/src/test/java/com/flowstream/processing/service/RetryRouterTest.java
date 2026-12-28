package com.flowstream.processing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.processing.domain.DlqMessageEntity;
import com.flowstream.processing.messaging.EventEnvelope;
import com.flowstream.processing.messaging.KafkaEventPublisher;
import com.flowstream.processing.repository.DlqMessageRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RetryRouterTest {

    private KafkaEventPublisher publisher;
    private DlqMessageRepository dlqRepository;
    private RetryRouter router;

    @BeforeEach
    void setUp() {
        publisher = mock(KafkaEventPublisher.class);
        dlqRepository = mock(DlqMessageRepository.class);
        router = new RetryRouter(publisher, dlqRepository, new ObjectMapper());
    }

    private EventEnvelope envelope() {
        return new EventEnvelope("event-1", "ORDER_CREATED", "1.0", "org-a", "src_erp", "k-1",
                Instant.now(), Instant.now(), "corr", Map.of("x", 1));
    }

    @Test
    void firstFailureRoutesToRetry1mWithIncrementedCount() {
        router.route("{}", envelope(), 0, new IllegalStateException("timeout"));

        verify(publisher).publishRetry(eq("flowstream.events.retry.1m"), eq("{}"), eq("org-a"), eq("src_erp"),
                eq("ORDER_CREATED"), eq(1));
        verify(publisher, never()).publishDlq(anyString(), anyString(), anyString(), anyString(), anyInt());
        verify(dlqRepository, never()).save(any());
    }

    @Test
    void secondFailureRoutesToRetry5m() {
        router.route("{}", envelope(), 1, new IllegalStateException("timeout"));

        verify(publisher).publishRetry(eq("flowstream.events.retry.5m"), eq("{}"), eq("org-a"), eq("src_erp"),
                eq("ORDER_CREATED"), eq(2));
    }

    @Test
    void exhaustedRetriesGoToDlqAndArePersistedForReplay() {
        router.route("{}", envelope(), 2, new IllegalStateException("still failing"));

        verify(publisher).publishDlq(eq("{}"), eq("org-a"), eq("src_erp"), eq("ORDER_CREATED"), eq(3));
        ArgumentCaptor<DlqMessageEntity> captor = ArgumentCaptor.forClass(DlqMessageEntity.class);
        verify(dlqRepository).save(captor.capture());
        assertThat(captor.getValue().getTopic()).isEqualTo("flowstream.events.dlq");
        assertThat(captor.getValue().getRetryCount()).isEqualTo(3);
        assertThat(captor.getValue().getOrganizationId()).isEqualTo("org-a");
    }
}
