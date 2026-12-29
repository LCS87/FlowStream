package com.flowstream.notification.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowstream.notification.domain.NotificationEntity;
import com.flowstream.notification.repository.NotificationChannelRepository;
import com.flowstream.notification.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notifdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driverClassName=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes",
        "flowstream.listeners.enabled=false"
})
@AutoConfigureMockMvc
@Transactional
class NotificationSecurityTests {

    private static final String ORG_A = "org-alpha";
    private static final String ORG_B = "org-beta";

    @Autowired MockMvc mockMvc;
    @Autowired NotificationRepository notificationRepository;
    @Autowired NotificationChannelRepository channelRepository;

    @BeforeEach
    void seed() {
        notificationRepository.save(new NotificationEntity("n1", ORG_A, "ALERT", "Alerta", "m1", "k1", "e1", "NEW", Instant.now()));
        notificationRepository.save(new NotificationEntity("n2", ORG_B, "ALERT", "Alerta B", "m2", "k2", "e2", "NEW", Instant.now()));
    }

    private JwtRequestPostProcessor token(String organizationId, String... roles) {
        return jwt().jwt(builder -> builder
                        .subject("user-1")
                        .claim("organization_id", organizationId)
                        .claim("roles", List.of(roles)))
                .authorities(java.util.Arrays.stream(roles)
                        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                        .toList());
    }

    @Test
    void notificationsRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void viewerListsOnlyOwnOrgNotifications() throws Exception {
        mockMvc.perform(get("/api/v1/notifications").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].organizationId").value(ORG_A));
    }

    @Test
    void viewerCannotCreateChannel() throws Exception {
        mockMvc.perform(post("/api/v1/notification-channels")
                        .with(token(ORG_A, "VIEWER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"hook\",\"type\":\"WEBHOOK\",\"targetUrl\":\"https://example.com/h\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCreatesChannel() throws Exception {
        mockMvc.perform(post("/api/v1/notification-channels")
                        .with(token(ORG_A, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"hook\",\"type\":\"WEBHOOK\",\"targetUrl\":\"https://example.com/h\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").value(ORG_A))
                .andExpect(jsonPath("$.name").value("hook"));
    }
}
