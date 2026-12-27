package com.flowstream.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowstream.api.domain.IntegrationEntity;
import com.flowstream.api.domain.IntegrationStatus;
import com.flowstream.api.domain.SourceEntity;
import com.flowstream.api.domain.SourceType;
import com.flowstream.api.domain.error.NotFoundException;
import com.flowstream.api.dto.IntegrationDtos.CreateIntegrationRequest;
import com.flowstream.api.repository.IntegrationRepository;
import com.flowstream.api.repository.SourceRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IntegrationServiceTest {

    private static final String ORG_A = "org-a";
    private static final String ORG_B = "org-b";

    private IntegrationRepository integrationRepository;
    private SourceRepository sourceRepository;
    private AuditService auditService;
    private IntegrationService service;

    @BeforeEach
    void setUp() {
        integrationRepository = mock(IntegrationRepository.class);
        sourceRepository = mock(SourceRepository.class);
        auditService = mock(AuditService.class);
        service = new IntegrationService(integrationRepository, sourceRepository, auditService);
    }

    @Test
    void createFailsWhenSourceDoesNotExist() {
        when(sourceRepository.existsById("src-x")).thenReturn(false);

        assertThatThrownBy(() -> service.create(ORG_A, "user-1",
                new CreateIntegrationRequest("src-x", "int", "https://api.example.com", null)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createFailsWhenSourceBelongsToAnotherTenant() {
        SourceEntity foreignSource = new SourceEntity(ORG_B, "src-x", SourceType.REST, null);
        when(sourceRepository.existsById("src-x")).thenReturn(true);
        when(sourceRepository.findById("src-x")).thenReturn(Optional.of(foreignSource));

        assertThatThrownBy(() -> service.create(ORG_A, "user-1",
                new CreateIntegrationRequest("src-x", "int", "https://api.example.com", null)))
                .isInstanceOf(NotFoundException.class);
        verify(integrationRepository, never()).save(any(IntegrationEntity.class));
    }

    @Test
    void createPersistsIntegrationAndAudits() {
        SourceEntity ownSource = new SourceEntity(ORG_A, "src-x", SourceType.REST, null);
        when(sourceRepository.existsById("src-x")).thenReturn(true);
        when(sourceRepository.findById("src-x")).thenReturn(Optional.of(ownSource));
        when(integrationRepository.save(any(IntegrationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IntegrationEntity created = service.create(ORG_A, "user-1",
                new CreateIntegrationRequest("src-x", "pedidos", "https://api.example.com", "retry=3"));

        assertThat(created.getOrganizationId()).isEqualTo(ORG_A);
        assertThat(created.getStatus()).isEqualTo(IntegrationStatus.ACTIVE);
        verify(auditService)
                .record(eq(ORG_A), eq("user-1"), eq("INTEGRATION_CREATED"), eq("Integration"), anyString(),
                        anyString());
    }

    @Test
    void changeStatusUpdatesEntityAndAuditsTransition() {
        IntegrationEntity entity =
                new IntegrationEntity(ORG_A, "src-x", "pedidos", "https://api.example.com", null);
        when(integrationRepository.findByIdAndOrganizationId("int-1", ORG_A)).thenReturn(Optional.of(entity));

        IntegrationEntity updated = service.changeStatus(ORG_A, "user-1", "int-1", IntegrationStatus.PAUSED);

        assertThat(updated.getStatus()).isEqualTo(IntegrationStatus.PAUSED);
        verify(auditService).record(eq(ORG_A), eq("user-1"), eq("INTEGRATION_STATUS_CHANGED"), eq("Integration"),
                anyString(), anyString());
    }

    @Test
    void changeStatusFromAnotherTenantIsNotFound() {
        when(integrationRepository.findByIdAndOrganizationId("int-1", ORG_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeStatus(ORG_B, "user-1", "int-1", IntegrationStatus.PAUSED))
                .isInstanceOf(NotFoundException.class);
    }
}
