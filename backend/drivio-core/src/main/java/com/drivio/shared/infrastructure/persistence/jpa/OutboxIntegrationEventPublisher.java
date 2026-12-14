package com.drivio.shared.infrastructure.persistence.jpa;

import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.application.port.out.OutboxMessageRepository;
import com.drivio.shared.domain.event.IntegrationEvent;
import com.drivio.shared.domain.model.OutboxMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Persists the event in the caller's business transaction; it never sends to Kafka directly. */
@Component
public class OutboxIntegrationEventPublisher implements IntegrationEventPublisher {
    private final OutboxMessageRepository repository;
    private final Clock clock;

    public OutboxIntegrationEventPublisher(OutboxMessageRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(IntegrationEvent event) {
        repository.save(OutboxMessage.create(event, clock.instant()));
    }
}
