package com.drivio.shared.infrastructure.messaging.outbox;

import com.drivio.shared.application.port.out.OutboxMessageRepository;
import com.drivio.shared.domain.model.OutboxMessage;
import com.drivio.shared.infrastructure.messaging.kafka.KafkaOutboxMessagePublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Polls and leases Outbox rows, then publishes them to Kafka with at-least-once semantics. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.outbox", name = "enabled", havingValue = "true")
public class OutboxPublishingJob {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublishingJob.class);

    private final OutboxMessageRepository repository;
    private final KafkaOutboxMessagePublisher publisher;
    private final Clock clock;
    private final int batchSize;
    private final Duration leaseDuration;
    private final Duration sendTimeout;
    private final OutboxRetryBackoffPolicy backoffPolicy;

    public OutboxPublishingJob(
            OutboxMessageRepository repository,
            KafkaOutboxMessagePublisher publisher,
            Clock clock,
            @Value("${drivio.messaging.outbox.batch-size:50}") int batchSize,
            @Value("${drivio.messaging.outbox.lease-duration:PT30S}") Duration leaseDuration,
            @Value("${drivio.messaging.outbox.send-timeout:PT5S}") Duration sendTimeout,
            @Value("${drivio.messaging.outbox.maximum-backoff:PT5M}") Duration maximumBackoff) {
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
        this.batchSize = batchSize;
        this.leaseDuration = leaseDuration;
        this.sendTimeout = sendTimeout;
        this.backoffPolicy = new OutboxRetryBackoffPolicy(maximumBackoff);
        if (batchSize < 1) throw new IllegalArgumentException("Outbox batch size must be positive");
        if (leaseDuration == null || leaseDuration.isNegative() || leaseDuration.isZero())
            throw new IllegalArgumentException("Outbox lease duration must be positive");
        if (sendTimeout == null || sendTimeout.isNegative() || sendTimeout.isZero())
            throw new IllegalArgumentException("Outbox send timeout must be positive");
        if (leaseDuration.compareTo(sendTimeout) <= 0)
            throw new IllegalArgumentException("Outbox lease duration must exceed Kafka send timeout");
    }

    @Scheduled(fixedDelayString = "${drivio.messaging.outbox.poll-interval:PT1S}")
    public void publishPendingMessages() {
        Instant now = clock.instant();
        UUID workerId = UUID.randomUUID();

        List<OutboxMessage> claimed = repository.claimReadyToPublish(
                now,
                now.plus(leaseDuration),
                batchSize,
                workerId
        );

        Map<OutboxMessage, CompletableFuture<SendResult<String, String>>> sends =
                new LinkedHashMap<>();

        for (OutboxMessage message : claimed) {
            try {
                // Start every send before waiting so the lease is not consumed by sequential network waits.
                sends.put(message, publisher.publish(message));
            } catch (Exception failure) {
                sends.put(message, CompletableFuture.failedFuture(failure));
            }
        }

        // One deadline applies to the whole concurrently-dispatched batch.
        // Applying sendTimeout separately to each future could make a batch of N slow sends
        // wait up to N * sendTimeout, outliving the lease and allowing another worker
        // to reclaim messages still being processed.
        long batchDeadlineNanos = System.nanoTime() + sendTimeout.toNanos();

        for (Map.Entry<OutboxMessage, CompletableFuture<SendResult<String, String>>> entry
                : sends.entrySet()) {

            OutboxMessage message = entry.getKey();

            try {
                long remainingNanos = batchDeadlineNanos - System.nanoTime();

                if (remainingNanos <= 0) {
                    throw new TimeoutException("Outbox batch send deadline exceeded");
                }

                entry.getValue().get(remainingNanos, TimeUnit.NANOSECONDS);

                boolean marked = repository.markPublished(
                        message.eventId(),
                        workerId,
                        clock.instant()
                );

                if (!marked) {
                    log.warn(
                            "Outbox event {} was sent but its lease is no longer owned by this worker",
                            message.eventId()
                    );
                }

            } catch (Exception failure) {
                if (failure instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }

                Duration delay = backoffPolicy.delayForAttempt(message.attempts());
                Instant retryAt = clock.instant().plus(delay);
                String error = describe(failure);

                try {
                    boolean scheduled = repository.scheduleRetry(
                            message.eventId(),
                            workerId,
                            retryAt,
                            error
                    );

                    if (scheduled) {
                        log.warn(
                                "Failed to publish outbox event {}. Retry scheduled at {}",
                                message.eventId(),
                                retryAt,
                                failure
                        );
                    } else {
                        log.warn(
                                "Failed to publish outbox event {}, but this worker no longer owns its lease",
                                message.eventId(),
                                failure
                        );
                    }

                } catch (RuntimeException schedulingFailure) {
                    schedulingFailure.addSuppressed(failure);

                    log.error(
                            "Could not schedule retry for outbox event {}. " +
                                    "Its lease will expire and allow a future worker to reclaim it.",
                            message.eventId(),
                            schedulingFailure
                    );
                }
            }
        }
    }

    private static String describe(Exception failure) {
        String message = failure.getMessage();
        String description = failure.getClass().getSimpleName()
                + (message == null || message.isBlank() ? "" : ": " + message);
        return description.length() <= 4000 ? description : description.substring(0, 4000);
    }
}
