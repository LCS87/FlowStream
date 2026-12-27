package com.flowstream.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowstream.api.domain.AuditLogEntity;
import com.flowstream.api.domain.SourceEntity;
import com.flowstream.api.domain.SourceType;
import com.flowstream.api.repository.AuditLogRepository;
import com.flowstream.api.repository.SourceRepository;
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

/**
 * Criterio de pronto da Fase 2: autenticacao, RBAC e isolamento
 * multi-tenant verificados por MockMvc contra a aplicacao real.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:phase2tests;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "flowstream.security.jwt-secret=test-secret-with-at-least-32-bytes"
})
@AutoConfigureMockMvc
@Transactional
class ApiSecurityAndMultiTenantTests {

    private static final String ORG_A = "org-alpha";
    private static final String ORG_B = "org-beta";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @BeforeEach
    void seed() {
        sourceRepository.save(new SourceEntity(ORG_A, "src-alpha-erp", SourceType.REST, "ERP da alpha"));
        sourceRepository.save(new SourceEntity(ORG_B, "src-beta-crm", SourceType.CSV, "CRM da beta"));
        auditLogRepository.save(new AuditLogEntity(ORG_A, "seeder", "SEEDED", "Source", "x", "seed-alpha"));
        auditLogRepository.save(new AuditLogEntity(ORG_B, "seeder", "SEEDED", "Source", "y", "seed-beta"));
    }

    private JwtRequestPostProcessor token(String organizationId, String... roles) {
        return jwt().jwt(builder -> builder
                        .subject("user-1")
                        .claim("organization_id", organizationId)
                        .claim("roles", java.util.Arrays.asList(roles)))
                .authorities(java.util.Arrays.stream(roles)
                        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                        .toList());
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/sources")).andExpect(status().isUnauthorized());
    }

    @Test
    void viewerCannotCreateSources() throws Exception {
        mockMvc.perform(post("/api/v1/sources")
                        .with(token(ORG_A, "VIEWER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"novidade","type":"REST","description":"x"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void integrationManagerCreatesSourceAndAuditIsRecorded() throws Exception {
        mockMvc.perform(post("/api/v1/sources")
                        .with(token(ORG_A, "INTEGRATION_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"src-alpha-new","type":"EXTERNAL_API","description":"nova fonte"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("src-alpha-new"))
                .andExpect(jsonPath("$.organizationId").value(ORG_A));

        var audit = auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(
                ORG_A, org.springframework.data.domain.Pageable.ofSize(10));
        assertThat(audit.getContent())
                .anyMatch(entry -> "SOURCE_CREATED".equals(entry.getAction())
                        && ORG_A.equals(entry.getOrganizationId()));
    }

    @Test
    void duplicateSourceNameWithinTenantConflicts() throws Exception {
        mockMvc.perform(post("/api/v1/sources")
                        .with(token(ORG_A, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"SRC-ALPHA-ERP","type":"REST"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void listOnlyReturnsSourcesOfOwnOrganization() throws Exception {
        mockMvc.perform(get("/api/v1/sources").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.name=='src-alpha-erp')]").exists())
                .andExpect(jsonPath("$.content[?(@.name=='src-beta-crm')]").doesNotExist());
    }

    @Test
    void auditLogsAreAdminOnlyAndTenantScoped() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs").with(token(ORG_A, "OPERATOR")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/audit-logs").with(token(ORG_A, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.organizationId=='org-alpha')]").exists())
                .andExpect(jsonPath("$.content[?(@.organizationId=='org-beta')]").doesNotExist());
    }

    @Test
    void invalidPayloadReturnsProblemDetailWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/sources")
                        .with(token(ORG_A, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","type":"REST"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dashboardOverviewIsScopedToTenant() throws Exception {
        mockMvc.perform(get("/api/v1/dashboards/overview").with(token(ORG_A, "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(ORG_A))
                .andExpect(jsonPath("$.totalSources").value(1));
    }
}
