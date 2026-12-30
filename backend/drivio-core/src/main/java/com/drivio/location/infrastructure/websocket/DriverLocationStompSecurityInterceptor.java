package com.drivio.location.infrastructure.websocket;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;

@Component
public class DriverLocationStompSecurityInterceptor implements ChannelInterceptor {

    private static final String LOCATION_SEND_DESTINATION = "/app/driver-location";
    private static final String PRIVATE_ACK_SUBSCRIPTION = "/user/queue/location-ack";
    private static final String OFFER_ACK_SEND_DESTINATION = "/app/driver-offers/ack";
    private static final String OFFER_RESPONSE_SEND_DESTINATION = "/app/driver-offers/respond";
    private static final String PRIVATE_OFFER_SUBSCRIPTION = "/user/queue/driver-offers";
    private static final String PRIVATE_OFFER_ACK_SUBSCRIPTION = "/user/queue/driver-offers/ack";
    private static final String PRIVATE_OFFER_RESPONSE_SUBSCRIPTION = "/user/queue/driver-offers/response";
    private static final String PRESENCE_HEARTBEAT_SEND_DESTINATION = "/app/driver-presence/heartbeat";
    private static final String PRIVATE_PRESENCE_HEARTBEAT_ACK_SUBSCRIPTION = "/user/queue/driver-presence/heartbeat-ack";

    private final JwtDecoder jwtDecoder;
    private final CurrentOnlineDriverProvider currentOnlineDriverProvider;

    public DriverLocationStompSecurityInterceptor(
            JwtDecoder jwtDecoder,
            CurrentOnlineDriverProvider currentOnlineDriverProvider
    ) {
        this.jwtDecoder = jwtDecoder;
        this.currentOnlineDriverProvider = currentOnlineDriverProvider;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                message, StompHeaderAccessor.class
        );
        if (accessor == null) {
            throw new AccessDeniedException("STOMP headers are required");
        }

        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
            return message;
        }

        if (accessor.getUser() == null) {
            throw new AccessDeniedException("Authenticated STOMP connection is required");
        }

        if (command == StompCommand.DISCONNECT || command == StompCommand.UNSUBSCRIBE) {
            return message;
        }

        String destination = accessor.getDestination();

        if (command == StompCommand.SEND
                && PRESENCE_HEARTBEAT_SEND_DESTINATION.equals(destination)) {
            return message;
        }

        if (command == StompCommand.SEND
                && LOCATION_SEND_DESTINATION.equals(destination)) {
            return message;
        }

        if (command == StompCommand.SEND
                && (OFFER_ACK_SEND_DESTINATION.equals(destination)
                || OFFER_RESPONSE_SEND_DESTINATION.equals(destination))) {
            // The controller resolves the authenticated principal to a driver id and
            // verifies ownership of the specific offer before changing its state.
            return message;
        }

        if (command == StompCommand.SUBSCRIBE
                && (PRIVATE_ACK_SUBSCRIPTION.equals(destination)
                || PRIVATE_PRESENCE_HEARTBEAT_ACK_SUBSCRIPTION.equals(destination))) {
            return message;
        }

        if (command == StompCommand.SUBSCRIBE
                && (PRIVATE_OFFER_SUBSCRIPTION.equals(destination)
                || PRIVATE_OFFER_ACK_SUBSCRIPTION.equals(destination)
                || PRIVATE_OFFER_RESPONSE_SUBSCRIPTION.equals(destination))) {
            requireOnlineDriver(accessor.getUser().getName());
            return message;
        }

        if (accessor.getMessageType() == SimpMessageType.HEARTBEAT) {
            return message;
        }

        throw new AccessDeniedException("STOMP destination is not allowed");
    }

    private void requireOnlineDriver(String principalName) {
        try {
            currentOnlineDriverProvider.requireCurrentOnlineDriver(principalName);
        } catch (DriverLocationAccessDeniedException exception) {
            throw new AccessDeniedException("Only an eligible online driver may access offer destinations", exception);
        }
    }

    private JwtAuthenticationToken authenticate(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new AccessDeniedException("Bearer token is required");
        }
        String token = authorizationHeader.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new AccessDeniedException("Bearer token is required");
        }
        try {
            Jwt jwt = jwtDecoder.decode(token);
            return new JwtAuthenticationToken(jwt);
        } catch (JwtException exception) {
            throw new AccessDeniedException("Bearer token is invalid", exception);
        }
    }
}
