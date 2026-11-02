package com.drivio.location.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record DriverLocation(
        UUID driverId,
        double latitude,
        double longitude,
        double speedMetersPerSecond,
        double heading,
        Instant recordedAt
) {

    public DriverLocation {
        Objects.requireNonNull(driverId, "Driver id is required");
        Objects.requireNonNull(recordedAt, "Location timestamp is required");
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }
        if (!Double.isFinite(speedMetersPerSecond)
                || speedMetersPerSecond < 0.0
                || speedMetersPerSecond > 100.0) {
            throw new IllegalArgumentException("Speed is outside accepted range");
        }
        if (!Double.isFinite(heading)) {
            throw new IllegalArgumentException("Heading must be finite");
        }
        heading = ((heading % 360.0) + 360.0) % 360.0;
    }
}