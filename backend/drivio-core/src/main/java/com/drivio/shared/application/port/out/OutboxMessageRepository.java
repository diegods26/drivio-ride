package com.drivio.shared.application.port.out;

import com.drivio.shared.domain.model.OutboxMessage;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxMessageRepository {
    OutboxMessage save(OutboxMessage message);
    Optional<OutboxMessage> findByEventId(UUID eventId);
    List<OutboxMessage> claimReadyToPublish(Instant now, Instant leaseUntil, int limit, UUID workerId);

    boolean markPublished(UUID eventId, UUID workerId, Instant publishedAt);

    boolean scheduleRetry(UUID eventId, UUID workerId, Instant retryAt, String error);
}
