package com.flowstream.processing.web;

import com.flowstream.processing.domain.error.NotFoundException;
import com.flowstream.processing.dto.ProcessingDtos.EventStatusResponse;
import com.flowstream.processing.repository.InconsistencyRepository;
import com.flowstream.processing.repository.ProcessedEventRepository;
import com.flowstream.processing.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Estado do evento no ciclo de vida (consistencia eventual explicita). */
@RestController
@RequestMapping("/api/v1/events")
public class EventStatusController {

    private final ProcessedEventRepository processedEventRepository;
    private final InconsistencyRepository inconsistencyRepository;

    public EventStatusController(
            ProcessedEventRepository processedEventRepository,
            InconsistencyRepository inconsistencyRepository) {
        this.processedEventRepository = processedEventRepository;
        this.inconsistencyRepository = inconsistencyRepository;
    }

    @GetMapping("/{eventId}")
    public EventStatusResponse status(@AuthenticationPrincipal Jwt jwt, @PathVariable("eventId") String eventId) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        String organizationId = user.organizationId();
        if (processedEventRepository.findByOrganizationIdAndEventId(organizationId, eventId).isPresent()) {
            return new EventStatusResponse(eventId, "PROCESSED");
        }
        if (inconsistencyRepository.existsByOrganizationIdAndEventId(organizationId, eventId)) {
            return new EventStatusResponse(eventId, "INCONSISTENT");
        }
        throw new NotFoundException("Event", eventId);
    }
}
