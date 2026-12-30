package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.HeartbeatDriverPresenceSessionUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;

import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DriverPresenceWebSocketControllerTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final String SESSION_ID = "server-session-123";

    private HeartbeatDriverPresenceSessionUseCase heartbeatUseCase;
    private DriverPresenceWebSocketController controller;

    @BeforeEach
    void setUp() {
        heartbeatUseCase = mock(
                HeartbeatDriverPresenceSessionUseCase.class
        );

        controller = new DriverPresenceWebSocketController(
                heartbeatUseCase
        );
    }

    @Test
    void shouldRenewAuthenticatedDriverSession() {
        Principal principal = principal(DRIVER_EMAIL);
        SimpMessageHeaderAccessor headers = headers(SESSION_ID);

        when(heartbeatUseCase.heartbeat(DRIVER_EMAIL, SESSION_ID))
                .thenReturn(true);

        var acknowledgement = controller.heartbeat(
                principal,
                headers
        );

        assertThat(acknowledgement.renewed()).isTrue();
        assertThat(acknowledgement.errorCode()).isNull();

        verify(heartbeatUseCase).heartbeat(
                DRIVER_EMAIL,
                SESSION_ID
        );
    }

    @Test
    void shouldRejectAcknowledgementWhenSessionIsNoLongerActive() {
        when(heartbeatUseCase.heartbeat(DRIVER_EMAIL, SESSION_ID))
                .thenReturn(false);

        var acknowledgement = controller.heartbeat(
                principal(DRIVER_EMAIL),
                headers(SESSION_ID)
        );

        assertThat(acknowledgement.renewed()).isFalse();
        assertThat(acknowledgement.errorCode())
                .isEqualTo("PRESENCE_SESSION_NOT_ACTIVE");
    }

    @Test
    void shouldRejectRequestWithoutAuthenticatedPrincipal() {
        assertThatThrownBy(() ->
                controller.heartbeat(
                        null,
                        headers(SESSION_ID)
                )
        ).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(heartbeatUseCase);
    }

    @Test
    void shouldRejectRequestWithoutSessionMetadata() {
        assertThatThrownBy(() ->
                controller.heartbeat(
                        principal(DRIVER_EMAIL),
                        headers(null)
                )
        ).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(heartbeatUseCase);
    }

    @Test
    void shouldRejectRequestWithBlankPrincipal() {
        assertThatThrownBy(() ->
                controller.heartbeat(
                        principal(" "),
                        headers(SESSION_ID)
                )
        ).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(heartbeatUseCase);
    }

    private Principal principal(String name) {
        return () -> name;
    }

    private SimpMessageHeaderAccessor headers(String sessionId) {
        SimpMessageHeaderAccessor accessor =
                SimpMessageHeaderAccessor.create();

        accessor.setSessionId(sessionId);

        return accessor;
    }
}
