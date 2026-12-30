package com.drivio.location.application.usecase;

import com.drivio.location.application.port.in.HeartbeatDriverPresenceSessionUseCase;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.application.port.out.DriverPresenceStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

@Service
public class HeartbeatDriverPresenceSessionService
        implements HeartbeatDriverPresenceSessionUseCase {

    private final AuthenticatedDriverProvider authenticatedDriverProvider;
    private final DriverPresenceStore presenceStore;
    private final Clock clock;
    private final Duration sessionTtl;

    public HeartbeatDriverPresenceSessionService(
            AuthenticatedDriverProvider authenticatedDriverProvider,
            DriverPresenceStore presenceStore,
            Clock clock,
            @Value("${drivio.location.presence.session-ttl:30s}")
            Duration sessionTtl
    ) {
        this.authenticatedDriverProvider =
                Objects.requireNonNull(authenticatedDriverProvider);

        this.presenceStore = Objects.requireNonNull(presenceStore);
        this.clock = Objects.requireNonNull(clock);
        this.sessionTtl = requirePositiveTtl(sessionTtl);
    }

    @Override
    public boolean heartbeat(
            String authenticatedSubject,
            String sessionId
    ) {
        var driverId =
                authenticatedDriverProvider.requireAuthenticatedDriver(
                        authenticatedSubject
                );

        return presenceStore.renew(
                driverId,
                sessionId,
                clock.instant(),
                sessionTtl
        );
    }

    private static Duration requirePositiveTtl(Duration ttl) {
        Objects.requireNonNull(ttl, "Presence session TTL is required");

        if (ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException(
                    "Presence session TTL must be at least one millisecond"
            );
        }

        return ttl;
    }
}
