
package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

class DriverPresenceWebSocketEventListenerTest {

    private static final String SESSION_ID = "websocket-session-123";
    private static final String DRIVER_EMAIL = "driver@example.com";

    private RegisterDriverPresenceSessionUseCase registerUseCase;
    private RemoveDriverPresenceSessionUseCase removeUseCase;
    private DriverPresenceWebSocketEventListener listener;

    @BeforeEach
    void setUp() {
        registerUseCase = mock(RegisterDriverPresenceSessionUseCase.class);
        removeUseCase = mock(RemoveDriverPresenceSessionUseCase.class);

        listener = new DriverPresenceWebSocketEventListener(
                registerUseCase,
                removeUseCase
        );
    }

    @Test
    void shouldRegisterPresenceWhenAuthenticatedSessionConnects() {
        SessionConnectedEvent event = new SessionConnectedEvent(
                this,
                message(SESSION_ID, principal(DRIVER_EMAIL))
        );

        listener.handleSessionConnected(event);

        assertNotNull(event.getUser());
        assertEquals(DRIVER_EMAIL, event.getUser().getName());

        assertEquals(
                SESSION_ID,
                org.springframework.messaging.simp.SimpMessageHeaderAccessor
                        .getSessionId(event.getMessage().getHeaders())
        );

        verify(registerUseCase).register(DRIVER_EMAIL, SESSION_ID);
        verifyNoInteractions(removeUseCase);
    }

    @Test
    void shouldIgnoreConnectionWithoutPrincipal() {
        SessionConnectedEvent event = new SessionConnectedEvent(
                this,
                message(SESSION_ID, null)
        );

        listener.handleSessionConnected(event);

        verifyNoInteractions(registerUseCase);
    }

    @Test
    void shouldIgnoreConnectionWithoutSessionId() {
        SessionConnectedEvent event = new SessionConnectedEvent(
                this,
                message(null, principal(DRIVER_EMAIL))
        );

        listener.handleSessionConnected(event);

        verifyNoInteractions(registerUseCase);
    }

    @Test
    void shouldNotPropagateRegistrationFailure() {
        doThrow(new IllegalStateException("Redis unavailable"))
                .when(registerUseCase)
                .register(DRIVER_EMAIL, SESSION_ID);

        SessionConnectedEvent event = new SessionConnectedEvent(
                this,
                message(SESSION_ID, principal(DRIVER_EMAIL))
        );

        listener.handleSessionConnected(event);

        verify(registerUseCase).register(DRIVER_EMAIL, SESSION_ID);
    }

    @Test
    void shouldRemoveOnlyDisconnectedSession() {
        SessionDisconnectEvent event = new SessionDisconnectEvent(
                this,
                message(SESSION_ID, principal(DRIVER_EMAIL)),
                SESSION_ID,
                CloseStatus.NORMAL
        );

        listener.handleSessionDisconnected(event);

        assertNotNull(event.getUser());
        assertEquals(DRIVER_EMAIL, event.getUser().getName());

        assertEquals(SESSION_ID, event.getSessionId());

        verify(removeUseCase).remove(DRIVER_EMAIL, SESSION_ID);
        verifyNoInteractions(registerUseCase);
    }

    @Test
    void shouldIgnoreDisconnectionWithoutPrincipal() {
        SessionDisconnectEvent event = new SessionDisconnectEvent(
                this,
                message(SESSION_ID, null),
                SESSION_ID,
                CloseStatus.NORMAL
        );

        listener.handleSessionDisconnected(event);

        verifyNoInteractions(removeUseCase);
    }

    @Test
    void shouldNotPropagateRemovalFailure() {
        doThrow(new IllegalStateException("Redis unavailable"))
                .when(removeUseCase)
                .remove(DRIVER_EMAIL, SESSION_ID);

        SessionDisconnectEvent event = new SessionDisconnectEvent(
                this,
                message(SESSION_ID, principal(DRIVER_EMAIL)),
                SESSION_ID,
                CloseStatus.NORMAL
        );

        listener.handleSessionDisconnected(event);

        verify(removeUseCase).remove(DRIVER_EMAIL, SESSION_ID);
    }

    private Message<byte[]> message(String sessionId, Principal principal) {
        StompHeaderAccessor accessor =
                StompHeaderAccessor.create(StompCommand.CONNECTED);

        accessor.setSessionId(sessionId);
        accessor.setUser(principal);

        return MessageBuilder.createMessage(
                new byte[0],
                accessor.getMessageHeaders()
        );
    }

    private Principal principal(String name) {
        return () -> name;
    }
}
