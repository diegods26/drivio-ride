
package com.drivio.ride.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

public class RideOfferExpirationMetrics {

    private static final String PREFIX =
            "drivio.ride.offers.expiration.";

    private final Timer batchDuration;

    private final Counter claimed;
    private final Counter expired;
    private final Counter notApplied;
    private final Counter failures;

    private final Counter retryScheduled;
    private final Counter retryNotScheduled;
    private final Counter retryFailed;
    private final MeterRegistry registry;

    public RideOfferExpirationMetrics(MeterRegistry registry) {
        this.registry = registry;

        this.batchDuration = Timer.builder(
                        PREFIX + "batch.duration"
                )
                .description("Duration of a ride offer expiration batch")
                .register(registry);

        this.claimed = Counter.builder(PREFIX + "claimed")
                .description("Number of ride offer attempts claimed for expiration")
                .register(registry);

        this.expired = Counter.builder(PREFIX + "expired")
                .description("Number of ride offer attempts successfully expired")
                .register(registry);

        this.notApplied = Counter.builder(PREFIX + "not.applied")
                .description("Number of expiration operations not applied")
                .register(registry);

        this.failures = Counter.builder(PREFIX + "failures")
                .description("Number of technical failures during expiration")
                .register(registry);

        this.retryScheduled = Counter.builder(PREFIX + "retry.scheduled")
                .description("Number of expiration retries successfully scheduled")
                .register(registry);

        this.retryNotScheduled = Counter.builder(PREFIX + "retry.not.scheduled")
                .description("Number of expiration retries not scheduled")
                .register(registry);

        this.retryFailed = Counter.builder(PREFIX + "retry.failed")
                .description("Number of technical failures while scheduling expiration retries")
                .register(registry);
    }

    public Timer.Sample startBatch() {
        return Timer.start(registry);
    }

    public void stopBatch(Timer.Sample sample) {
        sample.stop(batchDuration);
    }

    public void recordClaimed(int amount) {
        if (amount > 0) {
            claimed.increment(amount);
        }
    }

    public void recordExpired() {
        expired.increment();
    }

    public void recordNotApplied() {
        notApplied.increment();
    }

    public void recordFailure() {
        failures.increment();
    }

    public void recordRetryScheduled() {
        retryScheduled.increment();
    }

    public void recordRetryNotScheduled() {
        retryNotScheduled.increment();
    }

    public void recordRetryFailed() {
        retryFailed.increment();
    }
}
