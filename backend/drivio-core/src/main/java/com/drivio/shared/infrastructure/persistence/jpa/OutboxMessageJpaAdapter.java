package com.drivio.shared.infrastructure.persistence.jpa;

import com.drivio.shared.application.port.out.OutboxMessageRepository;
import com.drivio.shared.domain.model.OutboxMessage;
import com.drivio.shared.infrastructure.persistence.jpa.entity.OutboxMessageJpaEntity;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OutboxMessageJpaAdapter implements OutboxMessageRepository {
    private final OutboxMessageJpaRepository repository;
    @PersistenceContext
    private EntityManager entityManager;

    public OutboxMessageJpaAdapter(OutboxMessageJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public OutboxMessage save(OutboxMessage message) {
        return toDomain(repository.save(toEntity(message)));
    }

    @Override
    public Optional<OutboxMessage> findByEventId(UUID eventId) {
        return repository.findById(eventId).map(OutboxMessageJpaAdapter::toDomain);
    }

    @Override
    @Transactional
    public List<OutboxMessage> claimReadyToPublish(Instant now, Instant leaseUntil, int limit, UUID workerId) {
        if (limit < 1) throw new IllegalArgumentException("Limit must be positive");
        if (leaseUntil == null || !leaseUntil.isAfter(now))
            throw new IllegalArgumentException("Lease expiration must be after current time");
        if (workerId == null) throw new IllegalArgumentException("Worker id is required");

        @SuppressWarnings("unchecked")
        List<Object> claimedIds = entityManager.createNativeQuery("""
                WITH candidates AS (
                    SELECT candidate.event_id
                    FROM outbox_messages candidate
                    WHERE candidate.status = 'PENDING'
                      AND candidate.next_attempt_at <= :now
                      AND (candidate.locked_until IS NULL OR candidate.locked_until <= :now)
                      AND NOT EXISTS (
                          SELECT 1
                          FROM outbox_messages earlier
                          WHERE earlier.aggregate_type = candidate.aggregate_type
                            AND earlier.aggregate_id = candidate.aggregate_id
                            AND earlier.status = 'PENDING'
                            AND (earlier.occurred_at, earlier.created_at, earlier.event_id)
                                < (candidate.occurred_at, candidate.created_at, candidate.event_id)
                      )
                    ORDER BY candidate.next_attempt_at ASC, candidate.occurred_at ASC
                    LIMIT :batchLimit
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE outbox_messages AS outbox
                   SET locked_until = :leaseUntil,
                       locked_by = :workerId
                  FROM candidates
                 WHERE outbox.event_id = candidates.event_id
                RETURNING outbox.event_id
                """)
                .setParameter("now", now)
                .setParameter("leaseUntil", leaseUntil)
                .setParameter("workerId", workerId)
                .setParameter("batchLimit", limit)
                .getResultList();

        List<UUID> ids = claimedIds.stream().map(value -> (UUID) value).toList();
        return repository.findAllById(ids).stream().map(OutboxMessageJpaAdapter::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean markPublished(UUID eventId, UUID workerId, Instant publishedAt) {
        int updated = entityManager.createNativeQuery("""
                UPDATE outbox_messages
                   SET status = 'PUBLISHED', published_at = :publishedAt,
                       locked_until = NULL, locked_by = NULL, last_error = NULL
                 WHERE event_id = :eventId AND status = 'PENDING' AND locked_by = :workerId
                """)
                .setParameter("publishedAt", publishedAt)
                .setParameter("eventId", eventId)
                .setParameter("workerId", workerId)
                .executeUpdate();
        return updated == 1;
    }

    @Override
    @Transactional
    public boolean scheduleRetry(UUID eventId, UUID workerId, Instant retryAt, String error) {
        int updated = entityManager.createNativeQuery("""
                UPDATE outbox_messages
                   SET attempts = attempts + 1, next_attempt_at = :retryAt,
                       last_error = :error, locked_until = NULL, locked_by = NULL
                 WHERE event_id = :eventId AND status = 'PENDING' AND locked_by = :workerId
                """)
                .setParameter("retryAt", retryAt)
                .setParameter("error", error)
                .setParameter("eventId", eventId)
                .setParameter("workerId", workerId)
                .executeUpdate();
        return updated == 1;
    }

    private static OutboxMessageJpaEntity toEntity(OutboxMessage message) {
        return new OutboxMessageJpaEntity(message.eventId(), message.eventType(), message.schemaVersion(),
                message.aggregateType(), message.aggregateId(), message.occurredAt(), message.payloadJson(),
                message.correlationId(), message.causationId(), message.createdAt(), message.status(),
                message.attempts(), message.nextAttemptAt(), message.publishedAt(), message.lastError());
    }

    private static OutboxMessage toDomain(OutboxMessageJpaEntity entity) {
        return OutboxMessage.restore(entity.getEventId(), entity.getEventType(), entity.getSchemaVersion(),
                entity.getAggregateType(), entity.getAggregateId(), entity.getOccurredAt(), entity.getPayloadJson(),
                entity.getCorrelationId(), entity.getCausationId(), entity.getCreatedAt(), entity.getStatus(),
                entity.getAttempts(), entity.getNextAttemptAt(), entity.getPublishedAt(), entity.getLastError());
    }
}
