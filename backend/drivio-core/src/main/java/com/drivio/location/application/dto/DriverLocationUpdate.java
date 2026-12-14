package com.drivio.location.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DriverLocationUpdate(
        UUID driverId,
        double latitude,
        double longitude,
        double speedMetersPerSecond,
        double heading,
        Instant recordedAt
) {
}