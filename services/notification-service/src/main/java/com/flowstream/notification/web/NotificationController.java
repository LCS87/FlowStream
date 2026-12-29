package com.flowstream.notification.web;

import com.flowstream.notification.dto.NotificationDtos.NotificationResponse;
import com.flowstream.notification.security.AuthenticatedUser;
import com.flowstream.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Page<NotificationResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return notificationService.list(user.organizationId(), pageable);
    }
}
