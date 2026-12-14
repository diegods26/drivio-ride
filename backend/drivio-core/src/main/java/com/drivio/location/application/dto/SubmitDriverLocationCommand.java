package com.drivio.location.application.dto;

import java.time.Instant;

public record SubmitDriverLocationCommand(
        double latitude,
        double longitude,
        double speedMetersPerSecond,
        double heading,
        Instant recordedAt
) {
}