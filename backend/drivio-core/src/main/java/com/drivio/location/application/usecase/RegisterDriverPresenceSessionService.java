package com.drivio.location.application.usecase;

import com.drivio.location.application.exception.DriverPresenceSessionRegistrationException;
import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.application.port.out.DriverPresenceStore;
import com.drivio.location.domain.model.DriverPresenceSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Service
public class RegisterDriverPresenceSessionService
        implements RegisterDriverPresenceSessionUseCase {

    private final AuthenticatedDriverProvider authenticatedDriverProvider;
    private final DriverPresenceStore presenceStore;
    private final Clock clock;
    private final Duration sessionTtl;

    public RegisterDriverPresenceSessionService(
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
    public void register(String authenticatedSubject, String sessionId) {
        Instant connectedAt = clock.instant();

        var driverId =
                authenticatedDriverProvider.requireAuthenticatedDriver(
                        authenticatedSubject
                );

        DriverPresenceSession session = new DriverPresenceSession(
                sessionId,
                driverId,
                connectedAt,
                connectedAt,
                connectedAt.plus(sessionTtl)
        );

        boolean registered = presenceStore.register(session, sessionTtl);

        if (!registered) {
            throw new DriverPresenceSessionRegistrationException(
                    "Driver presence session could not be registered"
            );
        }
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
