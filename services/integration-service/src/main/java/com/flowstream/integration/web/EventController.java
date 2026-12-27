package com.flowstream.integration.web;

import com.flowstream.integration.dto.EventDtos.IngestEventRequest;
import com.flowstream.integration.dto.EventDtos.IngestEventResponse;
import com.flowstream.integration.security.AuthenticatedUser;
import com.flowstream.integration.service.IngestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ingestao assincrona: sempre responde 202 Accepted (o processamento ocorre
 * via Kafka). Exige header Idempotency-Key por contrato.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class EventController {

    private final IngestionService ingestionService;

    public EventController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/events")
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER','OPERATOR')")
    public ResponseEntity<IngestEventResponse> ingest(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @Valid @RequestBody IngestEventRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        IngestEventResponse response = ingestionService.ingestRest(
                user.organizationId(), idempotencyKey, correlationId, request);
        return ResponseEntity.accepted().body(response);
    }
}
