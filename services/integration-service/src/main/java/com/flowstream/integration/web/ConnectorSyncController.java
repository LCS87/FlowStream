package com.flowstream.integration.web;

import com.flowstream.integration.dto.EventDtos.SyncResponse;
import com.flowstream.integration.security.AuthenticatedUser;
import com.flowstream.integration.service.ConnectorService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dispara coleta no conector externo com resiliencia (CB/retry). */
@RestController
@RequestMapping("/api/v1/integrations")
public class ConnectorSyncController {

    private final ConnectorService connectorService;

    public ConnectorSyncController(ConnectorService connectorService) {
        this.connectorService = connectorService;
    }

    @PostMapping("/{id}/sync")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    public ResponseEntity<SyncResponse> sync(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") String id,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return ResponseEntity.accepted()
                .body(connectorService.sync(user.organizationId(), user.userId(), id, correlationId));
    }
}
