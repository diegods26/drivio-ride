package com.drivio.ride.application.dto;

import java.time.Instant;

public record RideLocationView(
        double latitude,
        double longitude,
        double speedMetersPerSecond,
        double heading,
        Instant recordedAt
) {
}
