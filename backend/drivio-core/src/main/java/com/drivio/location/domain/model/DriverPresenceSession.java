package com.drivio.location.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record DriverPresenceSession(
        String sessionId,
        UUID driverId,
        Instant connectedAt,
        Instant lastHeartbeatAt,
        Instant expiresAt
) {

    public DriverPresenceSession {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session id is required");
        }

        Objects.requireNonNull(driverId, "Driver id is required");
        Objects.requireNonNull(connectedAt, "Connection timestamp is required");
        Objects.requireNonNull(lastHeartbeatAt, "Heartbeat timestamp is required");
        Objects.requireNonNull(expiresAt, "Expiration timestamp is required");

        if (lastHeartbeatAt.isBefore(connectedAt)) {
            throw new IllegalArgumentException(
                    "Heartbeat cannot occur before connection"
            );
        }

        if (!expiresAt.isAfter(lastHeartbeatAt)) {
            throw new IllegalArgumentException(
                    "Expiration must occur after the last heartbeat"
            );
        }
    }
}