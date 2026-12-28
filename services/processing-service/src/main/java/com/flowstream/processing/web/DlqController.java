package com.flowstream.processing.web;

import com.flowstream.processing.dto.ProcessingDtos.DlqMessageResponse;
import com.flowstream.processing.dto.ProcessingDtos.ReplayResponse;
import com.flowstream.processing.repository.DlqMessageRepository;
import com.flowstream.processing.security.AuthenticatedUser;
import com.flowstream.processing.service.ReplayService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Listagem da DLQ e reprocessamento auditado (OPERATOR/ADMIN). */
@RestController
@RequestMapping("/api/v1/dlq")
public class DlqController {

    private final DlqMessageRepository dlqMessageRepository;
    private final ReplayService replayService;

    public DlqController(DlqMessageRepository dlqMessageRepository, ReplayService replayService) {
        this.dlqMessageRepository = dlqMessageRepository;
        this.replayService = replayService;
    }

    @GetMapping
    public Page<DlqMessageResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return dlqMessageRepository
                .findByOrganizationIdOrderByCreatedAtDesc(user.organizationId(), pageable)
                .map(DlqMessageResponse::from);
    }

    @PostMapping("/{messageId}/replay")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    public ResponseEntity<ReplayResponse> replay(
            @AuthenticationPrincipal Jwt jwt, @PathVariable("messageId") String messageId) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        String status = replayService.replay(user.organizationId(), user.userId(), messageId);
        return ResponseEntity.accepted().body(new ReplayResponse(messageId, status));
    }
}
