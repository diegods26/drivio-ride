package com.drivio.ride.application.dto;

import com.drivio.ride.domain.model.RideOfferStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Server-authoritative result of a driver response to one offer attempt. */
public record RideOfferResponseResult(
        UUID offerAttemptId,
        UUID rideId,
        RideOfferStatus status,
        Instant respondedAt,
        boolean idempotent
) {
    public RideOfferResponseResult {
        Objects.requireNonNull(offerAttemptId, "Offer attempt id is required");
        Objects.requireNonNull(rideId, "Ride id is required");
        Objects.requireNonNull(status, "Offer status is required");
        Objects.requireNonNull(respondedAt, "Response time is required");
    }
}
