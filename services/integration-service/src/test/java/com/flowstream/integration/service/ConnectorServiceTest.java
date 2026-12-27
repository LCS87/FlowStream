package com.flowstream.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowstream.integration.connector.ExternalFetcher;
import com.flowstream.integration.domain.ConnectorConfigEntity;
import com.flowstream.integration.dto.EventDtos.IngestEventResponse;
import com.flowstream.integration.repository.ConnectorConfigRepository;
import com.flowstream.integration.repository.OutboxEventRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ConnectorServiceTest {

    private static final String ORG_A = "org-a";

    private ConnectorConfigRepository connectorRepository;
    private IngestionService ingestionService;
    private ExternalFetcher externalFetcher;
    private OutboxEventRepository outboxEventRepository;
    private ConnectorService service;

    @BeforeEach
    void setUp() {
        connectorRepository = mock(ConnectorConfigRepository.class);
        ingestionService = mock(IngestionService.class);
        externalFetcher = mock(ExternalFetcher.class);
        outboxEventRepository = mock(OutboxEventRepository.class);
        service = new ConnectorService(
                connectorRepository, ingestionService, externalFetcher, outboxEventRepository);

        lenient().when(connectorRepository.findByIdAndOrganizationId("conn-1", ORG_A))
                .thenReturn(Optional.of(new ConnectorConfigEntity(
                        ORG_A, "pedidos-erp", "https://erp.example.com/orders", "ORDER_CREATED", "src_erp")));
        lenient().when(ingestionService.ingest(anyString(), anyString(),
                        org.mockito.ArgumentMatchers.<String>nullable(String.class),
                        anyString(), anyString(),
                        org.mockito.ArgumentMatchers.<String>nullable(String.class),
                        anyString(),
                        org.mockito.ArgumentMatchers.<java.time.Instant>nullable(java.time.Instant.class),
                        any()))
                .thenReturn(new IngestEventResponse("event-x", "RECEIVED", "key-x", false));
    }

    @Test
    void syncIngestsEachExternalItemWithStableIdempotencyKey() {
        Map<String, Object> item = Map.of("externalId", "98765", "amount", 1490.50);
        when(externalFetcher.fetch("https://erp.example.com/orders")).thenReturn(List.of(item));

        var response = service.sync(ORG_A, "user-1", "conn-1", "corr-1");

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.ingested()).isEqualTo(1);
        assertThat(response.duplicates()).isEqualTo(0);
        verify(ingestionService).ingest(
                eq(ORG_A), eq("conn-1:98765:" + item.hashCode()), eq("corr-1"),
                eq(String.valueOf(item)), eq("ORDER_CREATED"), isNull(), eq("src_erp"), isNull(), any());
    }

    @Test
    void syncMarksDuplicateWhenIdempotencyKeyAlreadyExists() {
        when(externalFetcher.fetch("https://erp.example.com/orders"))
                .thenReturn(List.of(Map.of("externalId", "98765")));
        when(ingestionService.ingest(anyString(), anyString(),
                        org.mockito.ArgumentMatchers.<String>nullable(String.class),
                        anyString(), anyString(),
                        org.mockito.ArgumentMatchers.<String>nullable(String.class),
                        anyString(),
                        org.mockito.ArgumentMatchers.<java.time.Instant>nullable(java.time.Instant.class),
                        any()))
                .thenReturn(new IngestEventResponse("event-x", "RECEIVED", "key-x", true));

        var response = service.sync(ORG_A, "user-1", "conn-1", null);

        assertThat(response.ingested()).isEqualTo(0);
        assertThat(response.duplicates()).isEqualTo(1);
    }

    @Test
    void repeatedFailuresOpenCircuitBreakerAndMarkConnectorDegradedWithAlert() {
        when(externalFetcher.fetch("https://erp.example.com/orders"))
                .thenThrow(new IllegalStateException("timeout"));

        service.sync(ORG_A, "user-1", "conn-1", null);
        service.sync(ORG_A, "user-1", "conn-1", null);
        var response = service.sync(ORG_A, "user-1", "conn-1", null);

        assertThat(response.status()).isEqualTo("DEGRADED");
        assertThat(response.ingested()).isEqualTo(0);

        var connector = connectorRepository.findByIdAndOrganizationId("conn-1", ORG_A).orElseThrow();
        assertThat(connector.getStatus()).isEqualTo(ConnectorConfigEntity.Status.DEGRADED);

        ArgumentCaptor<com.flowstream.integration.domain.OutboxEventEntity> captor =
                ArgumentCaptor.forClass(com.flowstream.integration.domain.OutboxEventEntity.class);
        verify(outboxEventRepository, org.mockito.Mockito.atLeast(3)).save(captor.capture());
        assertThat(captor.getAllValues())
                .anyMatch(outbox -> "flowstream.alerts".equals(outbox.getTopic())
                        && outbox.getPayload().contains("CONNECTOR_DEGRADED"));
    }

    @Test
    void connectorOfAnotherTenantIsNotFound() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> service.sync("org-beta", "user-1", "conn-1", null))
                .isInstanceOf(com.flowstream.integration.domain.error.NotFoundException.class);
    }
}
