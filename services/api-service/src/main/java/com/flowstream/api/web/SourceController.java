package com.flowstream.api.web;

import com.flowstream.api.dto.SourceDtos.CreateSourceRequest;
import com.flowstream.api.dto.SourceDtos.SourceResponse;
import com.flowstream.api.security.AuthenticatedUser;
import com.flowstream.api.service.SourceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fontes de dados: leitura liberada a todos os papeis autenticados;
 * criacao restrita a ADMIN e INTEGRATION_MANAGER (RBAC).
 */
@RestController
@RequestMapping("/api/v1/sources")
public class SourceController {

    private final SourceService sourceService;

    public SourceController(SourceService sourceService) {
        this.sourceService = sourceService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER')")
    public ResponseEntity<SourceResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateSourceRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        SourceResponse response = SourceResponse.from(
                sourceService.create(user.organizationId(), user.userId(), request));
        return ResponseEntity.status(201).body(response);
    }

    @GetMapping
    public Page<SourceResponse> list(
            @AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return sourceService.list(user.organizationId(), pageable).map(SourceResponse::from);
    }
}
