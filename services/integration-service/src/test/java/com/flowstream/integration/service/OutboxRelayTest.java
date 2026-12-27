package com.flowstream.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.domain.ReceivedEventEntity;
import com.flowstream.integration.repository.OutboxEventRepository;
import com.flowstream.integration.repository.ReceivedEventRepository;
import java.util.List;
import java.util.Optional;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class OutboxRelayTest {

    private OutboxEventRepository outboxRepository;
    private ReceivedEventRepository receivedEventRepository;
    private KafkaTemplate<String, String> kafkaTemplate;
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        outboxRepository = mock(OutboxEventRepository.class);
        receivedEventRepository = mock(ReceivedEventRepository.class);
        kafkaTemplate = mock(KafkaTemplate.class);
        relay = new OutboxRelay(outboxRepository, receivedEventRepository, kafkaTemplate, false, true);
    }

    private OutboxEventEntity pendingOutbox() {
        return new OutboxEventEntity(
                "ReceivedEvent", "event-1", IngestionService.TOPIC_RAW,
                "org-a:src_erp", "{\"eventId\":\"event-1\"}", "corr-1",
                "org-a", "ORDER_CREATED", "1.0");
    }

    @Test
    void publishesEnvelopeWithContractHeadersAndMarksSent() {
        OutboxEventEntity outbox = pendingOutbox();
        when(outboxRepository.findPendingForUpdate(10)).thenReturn(List.of(outbox));
        ReceivedEventEntity event =
                new ReceivedEventEntity("org-a", "src_erp", "ORDER_CREATED", "1.0", "k", "c", "{}", null);
        when(receivedEventRepository.findById("event-1")).thenReturn(Optional.of(event));
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(null));

        int sent = relay.relayOnce(10);

        assertThat(sent).isEqualTo(1);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<ProducerRecord<String, String>> captor =
                ArgumentCaptor.forClass((Class) ProducerRecord.class);
        verify(kafkaTemplate).send(captor.capture());
        ProducerRecord<String, String> record = captor.getValue();
        assertThat(record.topic()).isEqualTo("flowstream.events.raw");
        assertThat(record.key()).isEqualTo("org-a:src_erp");
        assertThat(record.value()).contains("event-1");
        var headers = record.headers().toArray();
        assertThat(java.util.Arrays.toString(headers))
                .contains("x-correlation-id")
                .contains("x-organization-id")
                .contains("x-event-type")
                .contains("x-schema-version")
                .contains("x-retry-count");
        assertThat(outbox.getStatus()).isEqualTo(OutboxEventEntity.Status.SENT);
        assertThat(event.getStatus()).isEqualTo(ReceivedEventEntity.Status.PUBLISHED);
    }

    @Test
    void publishFailureKeepsRowPendingAndThrows() {
        OutboxEventEntity outbox = pendingOutbox();
        when(outboxRepository.findPendingForUpdate(10)).thenReturn(List.of(outbox));
        java.util.concurrent.CompletableFuture<SendResult<String, String>> failed =
                new java.util.concurrent.CompletableFuture<>();
        failed.completeExceptionally(new IllegalStateException("broker down"));
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(failed);

        assertThatThrownBy(() -> relay.relayOnce(10))
                .isInstanceOf(IllegalStateException.class);

        assertThat(outbox.getStatus()).isEqualTo(OutboxEventEntity.Status.PENDING);
        assertThat(outbox.getAttempts()).isEqualTo(1);
        verify(outboxRepository, never()).save(any());
    }
}
