package com.drivio.location.domain.policy;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class LocationFreshnessPolicy {

    private final Duration maximumAge;
    private final Duration maximumFutureSkew;

    public LocationFreshnessPolicy(Duration maximumAge, Duration maximumFutureSkew) {
        this.maximumAge = requirePositive(maximumAge, "Maximum age");
        this.maximumFutureSkew = requirePositive(maximumFutureSkew, "Maximum future skew");
    }

    public boolean isAcceptable(Instant recordedAt, Instant now) {
        Objects.requireNonNull(recordedAt, "Recorded timestamp is required");
        Objects.requireNonNull(now, "Current timestamp is required");
        return !recordedAt.isBefore(now.minus(maximumAge))
                && !recordedAt.isAfter(now.plus(maximumFutureSkew));
    }

    public Duration maximumAge() {
        return maximumAge;
    }

    private static Duration requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name + " is required");
        if (value.isNegative() || value.isZero()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }
}