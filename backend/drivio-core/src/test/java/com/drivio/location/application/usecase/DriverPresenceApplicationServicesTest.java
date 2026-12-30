package com.drivio.location.application.usecase;

import com.drivio.location.application.exception.DriverPresenceSessionRegistrationException;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.application.port.out.DriverPresenceStore;
import com.drivio.location.domain.model.DriverPresenceSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DriverPresenceApplicationServicesTest {

    private static final Instant NOW =
            Instant.parse("2026-12-29T20:00:00Z");

    private static final Duration SESSION_TTL =
            Duration.ofSeconds(30);

    private static final String SUBJECT = "driver@example.com";

    private final UUID driverId = UUID.randomUUID();

    private AuthenticatedDriverProvider authenticatedDriverProvider;
    private DriverPresenceStore presenceStore;
    private Clock clock;

    @BeforeEach
    void setUp() {
        authenticatedDriverProvider =
                mock(AuthenticatedDriverProvider.class);

        presenceStore = mock(DriverPresenceStore.class);

        clock = Clock.fixed(NOW, ZoneOffset.UTC);

        when(authenticatedDriverProvider.requireAuthenticatedDriver(SUBJECT))
                .thenReturn(driverId);
    }

    @Test
    void shouldRegisterDriverPresenceSession() {
        RegisterDriverPresenceSessionService service =
                new RegisterDriverPresenceSessionService(
                        authenticatedDriverProvider,
                        presenceStore,
                        clock,
                        SESSION_TTL
                );

        when(presenceStore.register(any(), eq(SESSION_TTL)))
                .thenReturn(true);

        service.register(SUBJECT, "session-123");

        var captor =
                org.mockito.ArgumentCaptor.forClass(
                        DriverPresenceSession.class
                );

        verify(presenceStore).register(captor.capture(), eq(SESSION_TTL));

        DriverPresenceSession registeredSession = captor.getValue();

        assertThat(registeredSession.sessionId()).isEqualTo("session-123");
        assertThat(registeredSession.driverId()).isEqualTo(driverId);
        assertThat(registeredSession.connectedAt()).isEqualTo(NOW);
        assertThat(registeredSession.lastHeartbeatAt()).isEqualTo(NOW);
        assertThat(registeredSession.expiresAt())
                .isEqualTo(NOW.plus(SESSION_TTL));
    }

    @Test
    void shouldRejectRegistrationWhenStoreRejectsSession() {
        RegisterDriverPresenceSessionService service =
                new RegisterDriverPresenceSessionService(
                        authenticatedDriverProvider,
                        presenceStore,
                        clock,
                        SESSION_TTL
                );

        when(presenceStore.register(any(), eq(SESSION_TTL)))
                .thenReturn(false);

        assertThatThrownBy(
                () -> service.register(SUBJECT, "session-123")
        )
                .isInstanceOf(
                        DriverPresenceSessionRegistrationException.class
                );

        verify(presenceStore).register(any(), eq(SESSION_TTL));
    }

    @Test
    void shouldRenewAuthenticatedDriverPresenceSession() {
        HeartbeatDriverPresenceSessionService service =
                new HeartbeatDriverPresenceSessionService(
                        authenticatedDriverProvider,
                        presenceStore,
                        clock,
                        SESSION_TTL
                );

        when(presenceStore.renew(
                driverId,
                "session-123",
                NOW,
                SESSION_TTL
        )).thenReturn(true);

        boolean renewed = service.heartbeat(SUBJECT, "session-123");

        assertThat(renewed).isTrue();

        verify(presenceStore).renew(
                driverId,
                "session-123",
                NOW,
                SESSION_TTL
        );
    }

    @Test
    void shouldReturnFalseWhenPresenceSessionCannotBeRenewed() {
        HeartbeatDriverPresenceSessionService service =
                new HeartbeatDriverPresenceSessionService(
                        authenticatedDriverProvider,
                        presenceStore,
                        clock,
                        SESSION_TTL
                );

        when(presenceStore.renew(
                driverId,
                "session-123",
                NOW,
                SESSION_TTL
        )).thenReturn(false);

        boolean renewed = service.heartbeat(SUBJECT, "session-123");

        assertThat(renewed).isFalse();
    }

    @Test
    void shouldRemoveOnlyAuthenticatedDriverSession() {
        RemoveDriverPresenceSessionService service =
                new RemoveDriverPresenceSessionService(
                        authenticatedDriverProvider,
                        presenceStore
                );

        service.remove(SUBJECT, "session-123");

        verify(presenceStore).remove(driverId, "session-123");
    }

    @Test
    void shouldCheckPresenceUsingCurrentClockInstant() {
        CheckDriverPresenceService service =
                new CheckDriverPresenceService(
                        presenceStore,
                        clock
                );

        when(presenceStore.hasActiveSession(driverId, NOW))
                .thenReturn(true);

        boolean present = service.isPresent(driverId);

        assertThat(present).isTrue();

        verify(presenceStore).hasActiveSession(driverId, NOW);
    }
}
