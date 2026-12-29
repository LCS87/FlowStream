package com.flowstream.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.notification.domain.NotificationChannelEntity;
import com.flowstream.notification.domain.NotificationEntity;
import com.flowstream.notification.domain.error.NotFoundException;
import com.flowstream.notification.dto.NotificationDtos.ChannelRequest;
import com.flowstream.notification.dto.NotificationDtos.ChannelResponse;
import com.flowstream.notification.dto.NotificationDtos.NotificationResponse;
import com.flowstream.notification.repository.NotificationChannelRepository;
import com.flowstream.notification.repository.NotificationRepository;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationChannelRepository channelRepository;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationRepository notificationRepository,
                               NotificationChannelRepository channelRepository,
                               RestClient restClient,
                               ObjectMapper objectMapper) {
        this.notificationRepository = notificationRepository;
        this.channelRepository = channelRepository;
        this.restClient = restClient;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    @Transactional
    public NotificationEntity createIfAbsent(String organizationId, String type, String title, String message,
                                             String dedupeKey, String sourceEventId) {
        return notificationRepository.findByOrganizationIdAndDedupeKey(organizationId, dedupeKey)
                .orElseGet(() -> {
                    NotificationEntity entity = new NotificationEntity(
                            UUID.randomUUID().toString(), organizationId, type, title, message,
                            dedupeKey, sourceEventId, "NEW", Instant.now());
                    NotificationEntity saved = notificationRepository.save(entity);
                    dispatchToChannels(saved);
                    return saved;
                });
    }

    void dispatchToChannels(NotificationEntity notification) {
        List<NotificationChannelEntity> channels = channelRepository
                .findByOrganizationIdAndActiveTrue(notification.getOrganizationId());
        if (channels.isEmpty()) {
            notification.setStatus("NEW");
            notificationRepository.save(notification);
            return;
        }
        boolean anyFailure = false;
        boolean anySuccess = false;
        for (NotificationChannelEntity channel : channels) {
            try {
                sendWebhook(channel, notification);
                anySuccess = true;
            } catch (Exception e) {
                anyFailure = true;
                log.warn("Falha ao enviar webhook channel={} notification={} erro={}",
                        channel.getId(), notification.getId(), e.toString());
            }
        }
        if (anySuccess && !anyFailure) notification.setStatus("DELIVERED");
        else if (anySuccess) notification.setStatus("PARTIAL");
        else notification.setStatus("FAILED");
        notificationRepository.save(notification);
    }

    private void sendWebhook(NotificationChannelEntity channel, NotificationEntity notification) throws Exception {
        URI uri = URI.create(channel.getTargetUrl());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("targetUrl deve usar http/https");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", notification.getId());
        payload.put("organizationId", notification.getOrganizationId());
        payload.put("type", notification.getType());
        payload.put("title", notification.getTitle());
        payload.put("message", notification.getMessage());
        payload.put("sourceEventId", notification.getSourceEventId());
        payload.put("createdAt", notification.getCreatedAt().toString());
        restClient.post().uri(uri).header("Content-Type", "application/json")
                .body(objectMapper.writeValueAsString(payload)).retrieve().toBodilessEntity();
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(String organizationId, Pageable pageable) {
        return notificationRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable)
                .map(this::toResponse);
    }

    @Transactional
    public ChannelResponse createChannel(String organizationId, ChannelRequest request) {
        if (channelRepository.existsByOrganizationIdAndName(organizationId, request.name())) {
            throw new IllegalArgumentException("Ja existe canal com este nome para a organizacao");
        }
        URI uri = URI.create(request.targetUrl());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("targetUrl deve usar http/https");
        }
        NotificationChannelEntity entity = new NotificationChannelEntity(
                UUID.randomUUID().toString(), organizationId, request.name().trim(), request.type(),
                request.targetUrl().trim(), true, Instant.now());
        return toResponse(channelRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public Page<ChannelResponse> listChannels(String organizationId, Pageable pageable) {
        return channelRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable)
                .map(this::toResponse);
    }

    private NotificationResponse toResponse(NotificationEntity n) {
        return new NotificationResponse(n.getId(), n.getOrganizationId(), n.getType(), n.getTitle(),
                n.getMessage(), n.getDedupeKey(), n.getSourceEventId(), n.getStatus(), n.getCreatedAt());
    }

    private ChannelResponse toResponse(NotificationChannelEntity c) {
        return new ChannelResponse(c.getId(), c.getOrganizationId(), c.getName(), c.getType(),
                c.getTargetUrl(), c.isActive(), c.getCreatedAt());
    }
}
