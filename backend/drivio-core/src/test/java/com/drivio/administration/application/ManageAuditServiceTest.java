package com.drivio.administration.application;

import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.application.usecase.ManageAuditService;
import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import com.drivio.driver.application.port.out.CurrentAdministratorProvider;
import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ManageAuditServiceTest {

    private UUID administratorId;
    private CurrentAdministratorProvider administratorProvider;
    private AuditEventRepository repository;
    private ManageAuditService service;

    @BeforeEach
    void setUp() {
        administratorId = UUID.randomUUID();
        administratorProvider = mock(CurrentAdministratorProvider.class);
        repository = mock(AuditEventRepository.class);
        service = new ManageAuditService(administratorProvider, repository);
        when(administratorProvider.getCurrentAdministratorId()).thenReturn(administratorId);
    }

    @Test
    void shouldRecordSuccessfulAdministrativeAction() {
        UUID targetId = UUID.randomUUID();
        when(repository.save(any(AuditEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuditEvent event = service.record(
                AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE,
                targetId,
                AuditOutcome.SUCCESS,
                "active vehicle and valid license"
        );

        assertThat(event.actorId()).isEqualTo(administratorId);
        assertThat(event.targetId()).isEqualTo(targetId);
        verify(repository).save(any(AuditEvent.class));
    }

    @Test
    void shouldRejectAuditListForUnauthenticatedAdministrator() {
        when(administratorProvider.getCurrentAdministratorId())
                .thenThrow(new AdministratorAccessDeniedException());

        assertThatThrownBy(() -> service.list())
                .isInstanceOf(AdministratorAccessDeniedException.class);
        verify(repository, never()).findRecent(anyInt());
    }

    @Test
    void shouldListRecentAuditEvents() {
        AuditEvent event = AuditEvent.create(
                administratorId, AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE, UUID.randomUUID(),
                AuditOutcome.SUCCESS, "approved"
        );
        when(repository.findRecent(100)).thenReturn(List.of(event));

        assertThat(service.list()).hasSize(1);
    }
}
