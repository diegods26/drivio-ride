package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.HeartbeatDriverPresenceSessionUseCase;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class DriverPresenceWebSocketController {

    private static final String SESSION_NOT_ACTIVE =
            "PRESENCE_SESSION_NOT_ACTIVE";

    private final HeartbeatDriverPresenceSessionUseCase heartbeatUseCase;

    public DriverPresenceWebSocketController(
            HeartbeatDriverPresenceSessionUseCase heartbeatUseCase
    ) {
        this.heartbeatUseCase = heartbeatUseCase;
    }

    @MessageMapping("/driver-presence/heartbeat")
    @SendToUser("/queue/driver-presence/heartbeat-ack")
    public DriverPresenceHeartbeatAcknowledgement heartbeat(
            Principal principal,
            SimpMessageHeaderAccessor headers
    ) {
        if (principal == null
                || principal.getName() == null
                || principal.getName().isBlank()) {
            throw new AccessDeniedException(
                    "Authenticated STOMP principal is required"
            );
        }

        if (headers == null
                || headers.getSessionId() == null
                || headers.getSessionId().isBlank()) {
            throw new AccessDeniedException(
                    "Authenticated STOMP session is required"
            );
        }

        boolean renewed = heartbeatUseCase.heartbeat(
                principal.getName(),
                headers.getSessionId()
        );

        return new DriverPresenceHeartbeatAcknowledgement(
                renewed,
                renewed ? null : SESSION_NOT_ACTIVE
        );
    }

    public record DriverPresenceHeartbeatAcknowledgement(
            boolean renewed,
            String errorCode
    ) {
    }
}
