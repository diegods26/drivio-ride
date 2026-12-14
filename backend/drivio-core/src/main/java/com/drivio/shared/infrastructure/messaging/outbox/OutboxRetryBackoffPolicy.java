package com.drivio.shared.infrastructure.messaging.outbox;

import java.time.Duration;
import java.util.Objects;

/** Exponential retry delay capped to protect the broker and avoid hot retry loops. */
public final class OutboxRetryBackoffPolicy {
    private final Duration maximumBackoff;

    public OutboxRetryBackoffPolicy(Duration maximumBackoff) {
        this.maximumBackoff = Objects.requireNonNull(maximumBackoff);
        if (maximumBackoff.isNegative() || maximumBackoff.isZero())
            throw new IllegalArgumentException("Maximum backoff must be positive");
    }

    public Duration delayForAttempt(int currentAttempts) {
        if (currentAttempts < 0) throw new IllegalArgumentException("Attempt count cannot be negative");
        long exponent = Math.min(currentAttempts, 30);
        long seconds = 1L << exponent;
        Duration calculated = Duration.ofSeconds(seconds);
        return calculated.compareTo(maximumBackoff) > 0 ? maximumBackoff : calculated;
    }
}
