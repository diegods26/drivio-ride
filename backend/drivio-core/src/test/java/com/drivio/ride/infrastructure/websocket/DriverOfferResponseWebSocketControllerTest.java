package com.drivio.ride.infrastructure.websocket;

import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.ride.application.dto.RideOfferResponseResult;
import com.drivio.ride.application.port.in.RespondToRideOfferUseCase;
import com.drivio.ride.domain.model.RideOfferDecision;
import com.drivio.ride.domain.model.RideOfferStatus;
import org.junit.jupiter.api.Test;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class DriverOfferResponseWebSocketControllerTest {

    private final CurrentOnlineDriverProvider currentDriver = mock(CurrentOnlineDriverProvider.class);
    private final RespondToRideOfferUseCase respond = mock(RespondToRideOfferUseCase.class);
    private final DriverOfferResponseWebSocketController controller =
            new DriverOfferResponseWebSocketController(currentDriver, respond);

    @Test
    void shouldResolveAuthenticatedDriverAndAcceptOffer() {
        UUID driverId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        Instant respondedAt = Instant.parse("2026-12-13T12:00:02Z");
        when(currentDriver.requireCurrentOnlineDriver("driver@example.com")).thenReturn(driverId);
        when(respond.respond(attemptId, driverId, RideOfferDecision.ACCEPT)).thenReturn(
                new RideOfferResponseResult(attemptId, rideId, RideOfferStatus.ACCEPTED, respondedAt, false));

        var response = controller.respond(() -> "driver@example.com",
                new DriverOfferResponseWebSocketController.DriverOfferResponseRequest(
                        attemptId, RideOfferDecision.ACCEPT));

        assertThat(response.processed()).isTrue();
        assertThat(response.status()).isEqualTo(RideOfferStatus.ACCEPTED);
        assertThat(response.offerAttemptId()).isEqualTo(attemptId);
        verify(respond).respond(attemptId, driverId, RideOfferDecision.ACCEPT);
    }

    @Test
    void shouldReturnProcessedDeclineResult() {
        UUID driverId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        Instant respondedAt = Instant.parse("2026-12-13T12:00:02Z");
        when(currentDriver.requireCurrentOnlineDriver("driver@example.com")).thenReturn(driverId);
        when(respond.respond(attemptId, driverId, RideOfferDecision.DECLINE)).thenReturn(
                new RideOfferResponseResult(attemptId, rideId, RideOfferStatus.DECLINED, respondedAt, false));

        var response = controller.respond(() -> "driver@example.com",
                new DriverOfferResponseWebSocketController.DriverOfferResponseRequest(
                        attemptId, RideOfferDecision.DECLINE));

        assertThat(response.processed()).isTrue();
        assertThat(response.status()).isEqualTo(RideOfferStatus.DECLINED);
    }
}
