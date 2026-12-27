package com.flowstream.api.web;

import com.flowstream.api.dto.IntegrationDtos.CreateIntegrationRequest;
import com.flowstream.api.dto.IntegrationDtos.IntegrationResponse;
import com.flowstream.api.dto.IntegrationDtos.UpdateStatusRequest;
import com.flowstream.api.security.AuthenticatedUser;
import com.flowstream.api.service.IntegrationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Integracoes: leitura para qualquer papel autenticado; criacao exige
 * ADMIN/INTEGRATION_MANAGER; mudanca de status exige ADMIN/OPERATOR.
 * O endpoint /integrations/{id}/sync pertence ao integration-service
 * (rota especifica no Gateway).
 */
@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {

    private final IntegrationService integrationService;

    public IntegrationController(IntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER')")
    public ResponseEntity<IntegrationResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateIntegrationRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        IntegrationResponse response = IntegrationResponse.from(
                integrationService.create(user.organizationId(), user.userId(), request));
        return ResponseEntity.status(201).body(response);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    public IntegrationResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateStatusRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return IntegrationResponse.from(
                integrationService.changeStatus(user.organizationId(), user.userId(), id, request.status()));
    }

    @GetMapping
    public Page<IntegrationResponse> list(
            @AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return integrationService.list(user.organizationId(), pageable).map(IntegrationResponse::from);
    }
}
