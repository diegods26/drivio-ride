package com.drivio.ride.infrastructure.websocket;

import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.ride.application.dto.OfferDeliveryAcknowledgementResult;
import com.drivio.ride.application.port.in.AcknowledgeRideOfferDeliveryUseCase;
import org.junit.jupiter.api.Test;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class DriverOfferWebSocketControllerTest {

    private final CurrentOnlineDriverProvider currentDriver = mock(CurrentOnlineDriverProvider.class);
    private final AcknowledgeRideOfferDeliveryUseCase acknowledge = mock(AcknowledgeRideOfferDeliveryUseCase.class);
    private final DriverOfferWebSocketController controller =
            new DriverOfferWebSocketController(currentDriver, acknowledge);

    @Test
    void shouldResolveDriverFromAuthenticatedPrincipalAndReturnServerDeadline() {
        UUID driverId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        Instant deliveredAt = Instant.parse("2026-12-13T12:00:00Z");
        when(currentDriver.requireCurrentOnlineDriver("driver@example.com")).thenReturn(driverId);
        when(acknowledge.acknowledge(attemptId, driverId)).thenReturn(
                new OfferDeliveryAcknowledgementResult(attemptId, deliveredAt, deliveredAt.plusSeconds(10)));
        Principal principal = () -> "driver@example.com";

        var response = controller.acknowledge(principal,
                new DriverOfferWebSocketController.DriverOfferAcknowledgementRequest(attemptId));

        assertThat(response.acknowledged()).isTrue();
        assertThat(response.offerAttemptId()).isEqualTo(attemptId);
        assertThat(response.deliveredAt()).isEqualTo(deliveredAt);
        assertThat(response.expiresAt()).isEqualTo(deliveredAt.plusSeconds(10));
        verify(acknowledge).acknowledge(attemptId, driverId);
    }
}
