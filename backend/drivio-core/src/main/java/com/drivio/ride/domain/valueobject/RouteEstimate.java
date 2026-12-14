package com.drivio.ride.domain.valueobject;

import java.util.Objects;

/** Immutable route data returned by the configured routing provider. */
public record RouteEstimate(double distanceMeters, double durationSeconds, String encodedGeometry) {

    public RouteEstimate {
        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException("Route distance cannot be negative");
        }
        if (!Double.isFinite(durationSeconds) || durationSeconds < 0) {
            throw new IllegalArgumentException("Route duration cannot be negative");
        }
        Objects.requireNonNull(encodedGeometry, "Route geometry is required");
    }
}
