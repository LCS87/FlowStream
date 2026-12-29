package com.flowstream.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowstream.notification.domain.NotificationChannelEntity;
import com.flowstream.notification.domain.NotificationEntity;
import com.flowstream.notification.dto.NotificationDtos.ChannelRequest;
import com.flowstream.notification.repository.NotificationChannelRepository;
import com.flowstream.notification.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class NotificationServiceTest {

    NotificationRepository notificationRepository = mock(NotificationRepository.class);
    NotificationChannelRepository channelRepository = mock(NotificationChannelRepository.class);
    RestClient restClient = RestClient.builder().build(); // not used on no-channel path
    NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notificationRepository, channelRepository, restClient, new ObjectMapper());
    }

    @Test
    void createIfAbsentReturnsExistingWhenDuplicate() {
        NotificationEntity existing = new NotificationEntity("n1", "org-a", "ALERT", "t", "m", "k1", "e1", "NEW", Instant.now());
        when(notificationRepository.findByOrganizationIdAndDedupeKey("org-a", "k1")).thenReturn(Optional.of(existing));

        NotificationEntity result = service.createIfAbsent("org-a", "ALERT", "t", "m", "k1", "e1");

        assertThat(result.getId()).isEqualTo("n1");
        verify(notificationRepository, times(0)).save(any(NotificationEntity.class));
    }

    @Test
    void createIfAbsentPersistsWhenNew() {
        when(notificationRepository.findByOrganizationIdAndDedupeKey(anyString(), anyString())).thenReturn(Optional.empty());
        when(channelRepository.findByOrganizationIdAndActiveTrue("org-a")).thenReturn(List.of());
        when(notificationRepository.save(any(NotificationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationEntity result = service.createIfAbsent("org-a", "DLQ_EVENT", "Evento enviado para DLQ", "msg", "topic:0:1", "evt-1");

        assertThat(result.getOrganizationId()).isEqualTo("org-a");
        assertThat(result.getType()).isEqualTo("DLQ_EVENT");
        assertThat(result.getStatus()).isEqualTo("NEW");
        verify(notificationRepository, times(2)).save(any(NotificationEntity.class)); // create + status update
    }

    @Test
    void createChannelRejectsInvalidScheme() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                service.createChannel("org-a", new ChannelRequest("canal", "WEBHOOK", "ftp://example.com/hook")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
