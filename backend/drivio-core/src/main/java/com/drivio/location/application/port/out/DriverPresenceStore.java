package com.drivio.location.application.port.out;

import com.drivio.location.domain.model.DriverPresenceSession;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public interface DriverPresenceStore {

    boolean register(DriverPresenceSession session, Duration ttl);

    boolean renew(
            UUID driverId,
            String sessionId,
            Instant heartbeatAt,
            Duration ttl
    );

    void remove(UUID driverId, String sessionId);

    boolean hasActiveSession(UUID driverId, Instant now);
}