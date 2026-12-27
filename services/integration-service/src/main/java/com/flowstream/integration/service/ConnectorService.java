package com.flowstream.integration.service;

import com.flowstream.integration.connector.ExternalFetcher;
import com.flowstream.integration.domain.ConnectorConfigEntity;
import com.flowstream.integration.domain.OutboxEventEntity;
import com.flowstream.integration.domain.error.NotFoundException;
import com.flowstream.integration.dto.EventDtos.IngestEventResponse;
import com.flowstream.integration.dto.EventDtos.SyncResponse;
import com.flowstream.integration.repository.ConnectorConfigRepository;
import com.flowstream.integration.repository.OutboxEventRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Conectores externos com Resilience4j: Retry para falhas transitórias e
 * Circuit Breaker por conector (janela deslizante). Quando o breaker abre,
 * o conector e marcado DEGRADED e um alerta e gravado no outbox para o
 * topico flowstream.alerts (consumido pelo notification-service na Fase 5).
 */
@Service
public class ConnectorService {

    public static final String TOPIC_ALERTS = "flowstream.alerts";

    private final ConnectorConfigRepository connectorConfigRepository;
    private final IngestionService ingestionService;
    private final ExternalFetcher externalFetcher;
    private final OutboxEventRepository outboxEventRepository;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final io.github.resilience4j.retry.RetryRegistry retryRegistry;

    public ConnectorService(
            ConnectorConfigRepository connectorConfigRepository,
            IngestionService ingestionService,
            ExternalFetcher externalFetcher,
            OutboxEventRepository outboxEventRepository) {
        this.connectorConfigRepository = connectorConfigRepository;
        this.ingestionService = ingestionService;
        this.externalFetcher = externalFetcher;
        this.outboxEventRepository = outboxEventRepository;
        this.circuitBreakerRegistry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slidingWindowSize(5)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .build());
        this.retryRegistry = io.github.resilience4j.retry.RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(200))
                .build());
    }

    @Transactional
    public SyncResponse sync(String organizationId, String actor, String connectorId, String correlationId) {
        ConnectorConfigEntity connector = connectorConfigRepository
                .findByIdAndOrganizationId(connectorId, organizationId)
                .orElseThrow(() -> new NotFoundException("Connector", connectorId));

        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("connector-" + connectorId);
        Retry retry = retryRegistry.retry("connector-" + connectorId);

        List<Map<String, Object>> items;
        try {
            items = executeWithResilience(breaker, retry, connector);
        } catch (Exception failure) {
            connector.markDegraded();
            connectorConfigRepository.save(connector);
            publishDegradedAlert(connector, failure.getMessage());
            return new SyncResponse(connectorId, connector.getStatus().name(), 0, 0);
        }

        if (breaker.getState() == CircuitBreaker.State.HALF_OPEN || connector.getStatus()
                != ConnectorConfigEntity.Status.ACTIVE) {
            connector.markActive();
            connectorConfigRepository.save(connector);
        }

        int ingested = 0;
        int duplicates = 0;
        for (Map<String, Object> item : items) {
            String externalId = String.valueOf(item.getOrDefault("externalId", item.hashCode()));
            String idempotencyKey = "%s:%s:%s".formatted(connectorId, externalId, item.hashCode());
            IngestEventResponse result = ingestionService.ingest(
                    organizationId,
                    idempotencyKey,
                    correlationId,
                    String.valueOf(item),
                    connector.getEventType(),
                    null,
                    connector.getSourceId(),
                    null,
                    item);
            if (result.duplicate()) {
                duplicates++;
            } else {
                ingested++;
            }
        }
        return new SyncResponse(connectorId, connector.getStatus().name(), ingested, duplicates);
    }

    private List<Map<String, Object>> executeWithResilience(
            CircuitBreaker breaker, Retry retry, ConnectorConfigEntity connector) throws Exception {
        return Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(breaker,
                        () -> externalFetcher.fetch(connector.getEndpointUrl())))
                .get();
    }

    private void publishDegradedAlert(ConnectorConfigEntity connector, String reason) {
        String alertJson = """
                {"type":"CONNECTOR_DEGRADED","organizationId":"%s","connectorId":"%s","connectorName":"%s","reason":"%s"}"""
                .formatted(
                        connector.getOrganizationId(),
                        connector.getId(),
                        connector.getName(),
                        reason == null ? "unknown" : reason.replace("\"", "'"));
        OutboxEventEntity outbox = new OutboxEventEntity(
                "ConnectorConfig",
                connector.getId(),
                TOPIC_ALERTS,
                connector.getOrganizationId(),
                alertJson,
                null,
                connector.getOrganizationId(),
                "CONNECTOR_DEGRADED",
                "1.0");
        outboxEventRepository.save(outbox);
    }
}
