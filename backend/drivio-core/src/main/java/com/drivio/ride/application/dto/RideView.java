package com.drivio.ride.application.dto;

import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;

import java.time.Instant;
import java.util.UUID;

public record RideView(
        UUID id,
        UUID passengerId,
        UUID driverId,
        RideStatus status,
        double originLatitude,
        double originLongitude,
        double destinationLatitude,
        double destinationLongitude,
        FareEstimate fareEstimate,
        Money actualFare,
        Instant createdAt,
        Instant updatedAt
) {
}
