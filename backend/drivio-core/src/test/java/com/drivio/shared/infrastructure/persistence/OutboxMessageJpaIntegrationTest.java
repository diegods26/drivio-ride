package com.drivio.shared.infrastructure.persistence;

import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.application.port.out.OutboxMessageRepository;
import com.drivio.shared.domain.event.IntegrationEvent;
import com.drivio.shared.domain.model.OutboxMessage;
import com.drivio.shared.domain.model.OutboxStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class OutboxMessageJpaIntegrationTest {
    @Autowired private IntegrationEventPublisher eventPublisher;
    @Autowired private OutboxMessageRepository outboxRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    @Transactional
    void shouldPersistIntegrationEventAsPendingOutboxMessageInCurrentTransaction() {
        Instant occurredAt = Instant.parse("2026-12-04T18:00:00Z");
        UUID aggregateId = UUID.randomUUID();

        IntegrationEvent event = new IntegrationEvent(
                UUID.randomUUID(),
                "RideRequested",
                1,
                "Ride",
                aggregateId,
                occurredAt,
                "{\"rideId\":\"" + aggregateId + "\"}",
                UUID.randomUUID(),
                null
        );

        eventPublisher.publish(event);

        entityManager.flush();
        entityManager.clear();

        OutboxMessage restored = outboxRepository
                .findByEventId(event.eventId())
                .orElseThrow();

        assertThat(restored.eventType()).isEqualTo("RideRequested");
        assertThat(restored.aggregateId()).isEqualTo(aggregateId);
        assertThat(restored.payloadJson()).contains(aggregateId.toString());
        assertThat(restored.status()).isEqualTo(OutboxStatus.PENDING);
    }

    @Test
    void shouldRollbackOutboxRecordWhenCallerBusinessTransactionRollsBack() {
        Instant occurredAt = Instant.parse("2026-12-04T18:00:00Z");
        IntegrationEvent event = new IntegrationEvent(UUID.randomUUID(), "RideRequested", 1,
                "Ride", UUID.randomUUID(), occurredAt, "{\"rideId\":\"rollback-test\"}", null, null);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            eventPublisher.publish(event);
            throw new IllegalStateException("Simulated business failure");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(outboxRepository.findByEventId(event.eventId())).isEmpty();
    }

    @Test
    void shouldLeaseOutboxMessagesToOnlyOneWorkerAndMarkThemPublished() {
        Instant occurredAt = Instant.parse("2026-12-08T15:00:00Z");
        UUID aggregateId = UUID.randomUUID();
        IntegrationEvent event = new IntegrationEvent(UUID.randomUUID(), "RideRequested", 1,
                "Ride", aggregateId, occurredAt, "{\"rideId\":\"" + aggregateId + "\"}", null, null);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> eventPublisher.publish(event));

        Instant claimAt = Instant.now().plusSeconds(1);
        UUID firstWorker = UUID.randomUUID();
        UUID secondWorker = UUID.randomUUID();
        // The outbox is a shared queue: other integration tests (or earlier test runs)
        // may have left unrelated pending messages. Assert ownership of this event,
        // rather than assuming the entire queue contains only this fixture.
        var firstClaim = outboxRepository.claimReadyToPublish(
                claimAt, claimAt.plusSeconds(30), 10_000, firstWorker);
        var secondClaim = outboxRepository.claimReadyToPublish(
                claimAt, claimAt.plusSeconds(30), 10_000, secondWorker);

        assertThat(firstClaim).extracting(OutboxMessage::eventId).contains(event.eventId());
        assertThat(secondClaim).extracting(OutboxMessage::eventId).doesNotContain(event.eventId());
        assertThat(outboxRepository.markPublished(event.eventId(), secondWorker, claimAt.plusSeconds(2)))
                .isFalse();
        assertThat(outboxRepository.markPublished(event.eventId(), firstWorker, claimAt.plusSeconds(2)))
                .isTrue();
        assertThat(outboxRepository.findByEventId(event.eventId()).orElseThrow().status())
                .isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void shouldAllowAnotherWorkerToReclaimAnExpiredLease() {
        Instant occurredAt = Instant.now();
        IntegrationEvent event = new IntegrationEvent(UUID.randomUUID(), "RideRequested", 1,
                "Ride", UUID.randomUUID(), occurredAt, "{}", null, null);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> eventPublisher.publish(event));

        Instant firstClaimAt = Instant.now().plusSeconds(1);
        UUID firstWorker = UUID.randomUUID();
        UUID secondWorker = UUID.randomUUID();
        var firstClaim = outboxRepository.claimReadyToPublish(firstClaimAt, firstClaimAt.plusSeconds(2),
                10_000, firstWorker);
        assertThat(firstClaim).extracting(OutboxMessage::eventId).contains(event.eventId());

        Instant afterLease = firstClaimAt.plusSeconds(3);
        var secondClaim = outboxRepository.claimReadyToPublish(afterLease, afterLease.plusSeconds(30),
                10_000, secondWorker);
        assertThat(secondClaim).extracting(OutboxMessage::eventId).contains(event.eventId());
        assertThat(outboxRepository.markPublished(event.eventId(), firstWorker, afterLease)).isFalse();
        assertThat(outboxRepository.markPublished(event.eventId(), secondWorker, afterLease)).isTrue();
    }

    @Test
    void shouldPreservePendingEventOrderForTheSameAggregate() {
        UUID aggregateId = UUID.randomUUID();
        Instant firstOccurredAt = Instant.now().minusSeconds(2);
        IntegrationEvent first = new IntegrationEvent(UUID.randomUUID(), "RideRequested", 1,
                "Ride", aggregateId, firstOccurredAt, "{\"sequence\":1}", null, null);
        IntegrationEvent second = new IntegrationEvent(UUID.randomUUID(), "RideMatched", 1,
                "Ride", aggregateId, firstOccurredAt.plusSeconds(1), "{\"sequence\":2}", null, null);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            eventPublisher.publish(first);
            eventPublisher.publish(second);
        });

        Instant claimAt = Instant.now().plusSeconds(1);
        UUID workerId = UUID.randomUUID();
        var firstBatch = outboxRepository.claimReadyToPublish(claimAt, claimAt.plusSeconds(30), 10_000, workerId);
        assertThat(firstBatch).extracting(OutboxMessage::eventId).contains(first.eventId());

        assertThat(outboxRepository.markPublished(first.eventId(), workerId, claimAt.plusSeconds(1))).isTrue();
        var secondBatch = outboxRepository.claimReadyToPublish(
                claimAt.plusSeconds(2), claimAt.plusSeconds(32), 10_000, UUID.randomUUID());
        assertThat(secondBatch).extracting(OutboxMessage::eventId).contains(second.eventId());
    }

}
