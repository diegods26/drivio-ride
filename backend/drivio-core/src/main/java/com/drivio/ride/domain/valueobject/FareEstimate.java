package com.drivio.ride.domain.valueobject;

import java.util.Objects;

public record FareEstimate(Money fare, double estimatedDistanceKm, String method) {

    public FareEstimate {
        Objects.requireNonNull(fare, "Fare is required");
        Objects.requireNonNull(method, "Fare method is required");
        if (fare.isNegative()) {
            throw new IllegalArgumentException("Fare cannot be negative");
        }
        if (!Double.isFinite(estimatedDistanceKm) || estimatedDistanceKm < 0.0) {
            throw new IllegalArgumentException("Estimated distance is invalid");
        }
    }
}
