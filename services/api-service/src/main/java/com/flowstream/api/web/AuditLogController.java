package com.flowstream.api.web;

import com.flowstream.api.dto.AuditDtos.AuditLogResponse;
import com.flowstream.api.security.AuthenticatedUser;
import com.flowstream.api.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trilha de auditoria: leitura exclusiva de ADMIN, no tenant do token. */
@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Page<AuditLogResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return auditService.findByOrganization(user.organizationId(), pageable).map(AuditLogResponse::from);
    }
}
