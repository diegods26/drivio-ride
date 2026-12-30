package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
public class DriverPresenceWebSocketEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(DriverPresenceWebSocketEventListener.class);

    private final RegisterDriverPresenceSessionUseCase registerUseCase;
    private final RemoveDriverPresenceSessionUseCase removeUseCase;

    public DriverPresenceWebSocketEventListener(
            RegisterDriverPresenceSessionUseCase registerUseCase,
            RemoveDriverPresenceSessionUseCase removeUseCase
    ) {
        this.registerUseCase = registerUseCase;
        this.removeUseCase = removeUseCase;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        Principal principal = event.getUser();

        String sessionId = SimpMessageHeaderAccessor.getSessionId(
                event.getMessage().getHeaders()
        );

        if (!isValidSession(principal, sessionId)) {
            log.warn("Ignoring WebSocket connection event without valid session metadata");
            return;
        }

        try {
            registerUseCase.register(principal.getName(), sessionId);
        } catch (RuntimeException exception) {
            log.error(
                    "Could not register driver presence for WebSocket session {}",
                    sessionId,
                    exception
            );
        }
    }

    @EventListener
    public void handleSessionDisconnected(SessionDisconnectEvent event) {
        Principal principal = event.getUser();
        String sessionId = event.getSessionId();

        if (!isValidSession(principal, sessionId)) {
            log.warn("Ignoring WebSocket disconnection event without valid session metadata");
            return;
        }

        try {
            removeUseCase.remove(principal.getName(), sessionId);
        } catch (RuntimeException exception) {
            log.error(
                    "Could not remove driver presence for WebSocket session {}",
                    sessionId,
                    exception
            );
        }
    }

    private boolean isValidSession(Principal principal, String sessionId) {
        return principal != null
                && principal.getName() != null
                && !principal.getName().isBlank()
                && sessionId != null
                && !sessionId.isBlank();
    }
}
