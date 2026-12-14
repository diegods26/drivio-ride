package com.drivio.ride.application.dto;

import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Minimal, immutable offer data sent only to the driver assigned to this attempt. */
public record DriverRideOfferMessage(
        UUID offerAttemptId,
        UUID rideId,
        RideCategory category,
        BigDecimal estimatedFare,
        String currency,
        Coordinate pickup,
        Coordinate destination,
        double driverToPickupDistanceMeters,
        double driverToPickupDurationSeconds,
        double passengerTripDistanceMeters,
        double passengerTripDurationSeconds,
        Instant createdAt
) {
    public DriverRideOfferMessage {
        Objects.requireNonNull(offerAttemptId, "Offer attempt id is required");
        Objects.requireNonNull(rideId, "Ride id is required");
        Objects.requireNonNull(category, "Ride category is required");
        Objects.requireNonNull(estimatedFare, "Estimated fare is required");
        if (currency == null || currency.isBlank()) throw new IllegalArgumentException("Currency is required");
        Objects.requireNonNull(pickup, "Pickup coordinate is required");
        Objects.requireNonNull(destination, "Destination coordinate is required");
        Objects.requireNonNull(createdAt, "Creation time is required");
    }
}
