package com.drivio.administration.application.usecase;

import com.drivio.administration.application.dto.AuditEventView;
import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import com.drivio.driver.application.port.out.CurrentAdministratorProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageAuditService {

    private final CurrentAdministratorProvider administratorProvider;
    private final AuditEventRepository repository;

    public ManageAuditService(
            CurrentAdministratorProvider administratorProvider,
            AuditEventRepository repository
    ) {
        this.administratorProvider = administratorProvider;
        this.repository = repository;
    }

    @Transactional
    public AuditEvent record(
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            AuditOutcome outcome,
            String metadata
    ) {
        UUID administratorId = administratorProvider.getCurrentAdministratorId();
        return repository.save(AuditEvent.create(
                administratorId, action, targetType, targetId, outcome, metadata
        ));
    }

    @Transactional(readOnly = true)
    public List<AuditEventView> list() {
        administratorProvider.getCurrentAdministratorId();
        return repository.findRecent(100).stream()
                .map(event -> new AuditEventView(
                        event.id(), event.actorId(), event.action(), event.targetType(),
                        event.targetId(), event.outcome(), event.metadata(), event.occurredAt()
                ))
                .toList();
    }
}
