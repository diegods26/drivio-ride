package com.drivio.ride.infrastructure.websocket;

import com.drivio.ride.application.dto.DriverRideOfferMessage;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class SpringRideOfferDeliveryGatewayTest {

    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
    private final SimpUserRegistry users = mock(SimpUserRegistry.class);
    private final SpringRideOfferDeliveryGateway gateway =
            new SpringRideOfferDeliveryGateway(messaging, users);

    @Test
    void shouldSendOnlyToTheResolvedDriversPrivateQueue() {
        SimpUser user = mock(SimpUser.class);
        when(user.getSessions()).thenReturn(Set.of(mock(SimpSession.class)));
        when(users.getUser("driver@example.com")).thenReturn(user);
        DriverRideOfferMessage message = new DriverRideOfferMessage(
                UUID.randomUUID(), UUID.randomUUID(), RideCategory.STANDARD,
                new BigDecimal("20.00"), "BRL",
                new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65),
                1_000, 200, 4_000, 800, Instant.parse("2026-12-13T12:00:00Z"));

        assertThat(gateway.sendToDriver("driver@example.com", message)).isTrue();

        verify(messaging).convertAndSendToUser(
                "driver@example.com", "/queue/driver-offers", message);
    }

    @Test
    void shouldNotClaimDeliveryWhenDriverHasNoLiveSession() {
        when(users.getUser("driver@example.com")).thenReturn(null);

        assertThat(gateway.sendToDriver("driver@example.com", mock(DriverRideOfferMessage.class))).isFalse();

        verifyNoInteractions(messaging);
    }
}
