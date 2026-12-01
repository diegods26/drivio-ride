package com.drivio.administration.infrastructure.persistence.jpa;

import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.infrastructure.persistence.jpa.entity.AdministrationAuditJpaEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AdministrationAuditJpaAdapter implements AuditEventRepository {

    private final AdministrationAuditJpaRepository repository;

    public AdministrationAuditJpaAdapter(AdministrationAuditJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public AuditEvent save(AuditEvent event) {
        repository.save(new AdministrationAuditJpaEntity(
                event.id(), event.actorId(), event.action(), event.targetType(),
                event.targetId(), event.outcome(), event.metadata(), event.occurredAt()
        ));
        return event;
    }

    @Override
    public List<AuditEvent> findRecent(int limit) {
        return repository.findAllByOrderByOccurredAtDesc(PageRequest.of(0, limit)).stream()
                .map(entity -> AuditEvent.restore(
                        entity.getId(), entity.getActorId(), entity.getAction(),
                        entity.getTargetType(), entity.getTargetId(), entity.getOutcome(),
                        entity.getMetadata(), entity.getOccurredAt()
                ))
                .toList();
    }
}
