package com.flowstream.processing.web;

import com.flowstream.processing.dto.ProcessingDtos.InconsistencyResponse;
import com.flowstream.processing.security.AuthenticatedUser;
import com.flowstream.processing.repository.InconsistencyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Consulta de inconsistencias, sempre no tenant do token. */
@RestController
@RequestMapping("/api/v1/inconsistencies")
public class InconsistencyController {

    private final InconsistencyRepository inconsistencyRepository;

    public InconsistencyController(InconsistencyRepository inconsistencyRepository) {
        this.inconsistencyRepository = inconsistencyRepository;
    }

    @GetMapping
    public Page<InconsistencyResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return inconsistencyRepository
                .findByOrganizationIdOrderByCreatedAtDesc(user.organizationId(), pageable)
                .map(InconsistencyResponse::from);
    }
}
