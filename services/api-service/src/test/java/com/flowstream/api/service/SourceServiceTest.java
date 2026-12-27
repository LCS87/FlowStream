package com.flowstream.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowstream.api.domain.SourceEntity;
import com.flowstream.api.domain.SourceType;
import com.flowstream.api.domain.error.ConflictException;
import com.flowstream.api.dto.SourceDtos.CreateSourceRequest;
import com.flowstream.api.repository.SourceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SourceServiceTest {

    private SourceRepository repository;
    private AuditService auditService;
    private SourceService service;

    @BeforeEach
    void setUp() {
        repository = mock(SourceRepository.class);
        auditService = mock(AuditService.class);
        service = new SourceService(repository, auditService);
    }

    @Test
    void createRejectsDuplicatedNameWithinTenant() {
        when(repository.existsByOrganizationIdAndNameIgnoreCase("org-1", "dup")).thenReturn(true);

        assertThatThrownBy(() -> service.create("org-1", "user-1", new CreateSourceRequest("dup", SourceType.REST, "d")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createPersistsTenantScopedSourceAndAudits() {
        when(repository.existsByOrganizationIdAndNameIgnoreCase(anyString(), anyString())).thenReturn(false);
        when(repository.save(any(SourceEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SourceEntity created = service.create(
                "org-1", "user-1", new CreateSourceRequest("financeiro", SourceType.JSON, "desc"));

        ArgumentCaptor<SourceEntity> captor = ArgumentCaptor.forClass(SourceEntity.class);
        verify(repository).save(captor.capture());
        assertThat(created.getOrganizationId()).isEqualTo("org-1");
        assertThat(captor.getValue().getType()).isEqualTo(SourceType.JSON);
        verify(auditService)
                .record(eq("org-1"), eq("user-1"), eq("SOURCE_CREATED"), eq("Source"), anyString(), anyString());
    }
}
