package com.drivio.location.infrastructure.websocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DriverLocationStompSecurityInterceptorTest {

    private JwtDecoder jwtDecoder;
    private CurrentOnlineDriverProvider currentOnlineDriverProvider;
    private DriverLocationStompSecurityInterceptor interceptor;
    private MessageChannel channel;

    @BeforeEach
    void setUp() {
        jwtDecoder = mock(JwtDecoder.class);
        currentOnlineDriverProvider = mock(CurrentOnlineDriverProvider.class);
        when(currentOnlineDriverProvider.requireCurrentOnlineDriver("driver@example.com"))
                .thenReturn(java.util.UUID.randomUUID());
        interceptor = new DriverLocationStompSecurityInterceptor(jwtDecoder, currentOnlineDriverProvider);
        channel = mock(MessageChannel.class);
    }

    @Test
    void shouldAuthenticateStompConnectUsingBearerJwt() {
        Jwt jwt = Jwt.withTokenValue("verified-token")
                .header("alg", "RS256")
                .subject("driver@example.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        when(jwtDecoder.decode("verified-token")).thenReturn(jwt);
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer verified-token");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        interceptor.preSend(message, channel);

        assertThat(accessor.getUser()).isInstanceOf(JwtAuthenticationToken.class);
        assertThat(accessor.getUser().getName()).isEqualTo("driver@example.com");
    }

    @Test
    void shouldRejectConnectWithoutBearerToken() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRejectSubscriptionToAnyNonPrivateDestination() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/drivers/nearby");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldAllowOnlyThePrivateAcknowledgmentSubscription() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/location-ack");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
    }

    @Test
    void shouldAllowOnlyDriverLocationSendDestination() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/driver-location");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
    }


    @Test
    void shouldAllowOnlyAnEligibleOnlineDriverToSubscribeToPrivateOfferQueues() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/driver-offers");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
        org.mockito.Mockito.verify(currentOnlineDriverProvider)
                .requireCurrentOnlineDriver("driver@example.com");
    }

    @Test
    void shouldRejectPassengerSubscriptionToPrivateOfferQueues() {
        doThrow(new DriverLocationAccessDeniedException())
                .when(currentOnlineDriverProvider).requireCurrentOnlineDriver("passenger@example.com");
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/driver-offers");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "passenger@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldAllowAuthenticatedOfferAcknowledgementDestinationThroughToController() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/driver-offers/ack");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
    }

    @Test
    void shouldAllowAuthenticatedOfferResponseDestinationThroughToController() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/driver-offers/respond");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
    }

    @Test
    void shouldAllowOnlyEligibleDriverToSubscribeToPrivateOfferResponseQueue() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/driver-offers/response");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "driver@example.com", "", List.of()
        ));
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
        org.mockito.Mockito.verify(currentOnlineDriverProvider).requireCurrentOnlineDriver("driver@example.com");
    }


}
