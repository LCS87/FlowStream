package com.flowstream.api.web;

import com.flowstream.api.dto.DashboardDtos.OverviewResponse;
import com.flowstream.api.security.AuthenticatedUser;
import com.flowstream.api.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** KPIs agregados por organizacao (qualquer papel autenticado). */
@RestController
@RequestMapping("/api/v1/dashboards")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public OverviewResponse overview(@AuthenticationPrincipal Jwt jwt) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return dashboardService.overview(user.organizationId());
    }
}
