package com.flowstream.notification.web;

import com.flowstream.notification.dto.NotificationDtos.ChannelRequest;
import com.flowstream.notification.dto.NotificationDtos.ChannelResponse;
import com.flowstream.notification.security.AuthenticatedUser;
import com.flowstream.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notification-channels")
public class NotificationChannelController {

    private final NotificationService notificationService;

    public NotificationChannelController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER')")
    public ResponseEntity<ChannelResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody ChannelRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(notificationService.createChannel(user.organizationId(), request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER','OPERATOR')")
    public Page<ChannelResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return notificationService.listChannels(user.organizationId(), pageable);
    }
}
