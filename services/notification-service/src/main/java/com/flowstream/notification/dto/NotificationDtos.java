package com.flowstream.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationResponse(String id, String organizationId, String type, String title, String message,
                                       String dedupeKey, String sourceEventId, String status, Instant createdAt) {}

    public record ChannelRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Pattern(regexp = "WEBHOOK") String type,
            @NotBlank @Size(max = 1000) String targetUrl) {}

    public record ChannelResponse(String id, String organizationId, String name, String type,
                                  String targetUrl, boolean active, Instant createdAt) {}
}
