package com.drivio.ride.domain.valueobject;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** The driver's response window starts when the offer is actually made available. */
public record OfferAvailabilityWindow(Instant offeredAt, Instant expiresAt) {
    public static final Duration TTL = Duration.ofSeconds(10);

    public OfferAvailabilityWindow {
        Objects.requireNonNull(offeredAt, "Offer availability time is required");
        Objects.requireNonNull(expiresAt, "Offer expiration time is required");
        if (!expiresAt.equals(offeredAt.plus(TTL))) {
            throw new IllegalArgumentException("Offer must expire exactly 10 seconds after becoming available");
        }
    }

    public static OfferAvailabilityWindow start(Instant offeredAt) {
        Instant start = Objects.requireNonNull(offeredAt, "Offer availability time is required");
        return new OfferAvailabilityWindow(start, start.plus(TTL));
    }

    public boolean acceptsResponseAt(Instant at) {
        Instant responseAt = Objects.requireNonNull(at, "Response time is required");
        return !responseAt.isBefore(offeredAt) && responseAt.isBefore(expiresAt);
    }

    public boolean isExpiredAt(Instant at) {
        return !Objects.requireNonNull(at, "Current time is required").isBefore(expiresAt);
    }
}
