package com.drivio.ride.infrastructure.websocket;

import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.ride.application.dto.RideOfferResponseResult;
import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.port.in.RespondToRideOfferUseCase;
import com.drivio.ride.domain.model.RideOfferDecision;
import com.drivio.ride.domain.model.RideOfferStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

/** Authenticated WebSocket endpoint for accepting or declining a delivered driver offer. */
@Controller
@Validated
public class DriverOfferResponseWebSocketController {

    private final CurrentOnlineDriverProvider currentOnlineDriverProvider;
    private final RespondToRideOfferUseCase respondToRideOfferUseCase;

    public DriverOfferResponseWebSocketController(
            CurrentOnlineDriverProvider currentOnlineDriverProvider,
            RespondToRideOfferUseCase respondToRideOfferUseCase
    ) {
        this.currentOnlineDriverProvider = currentOnlineDriverProvider;
        this.respondToRideOfferUseCase = respondToRideOfferUseCase;
    }

    @MessageMapping("/driver-offers/respond")
    @SendToUser("/queue/driver-offers/response")
    public DriverOfferResponse respond(Principal principal, @Valid @Payload DriverOfferResponseRequest request) {
        if (principal == null) throw new AccessDeniedException("Authenticated driver principal is required");
        UUID driverId = currentOnlineDriverProvider.requireCurrentOnlineDriver(principal.getName());
        RideOfferResponseResult result = respondToRideOfferUseCase.respond(
                request.offerAttemptId(), driverId, request.decision());
        return DriverOfferResponse.success(result);
    }

    @MessageExceptionHandler(RideOfferAcknowledgementRejectedException.class)
    @SendToUser("/queue/driver-offers/response")
    public DriverOfferResponse handleRejectedResponse(RideOfferAcknowledgementRejectedException exception) {
        return new DriverOfferResponse(false, null, null, null, false, exception.errorCode());
    }

    public record DriverOfferResponseRequest(@NotNull UUID offerAttemptId,
                                             @NotNull RideOfferDecision decision) { }

    public record DriverOfferResponse(boolean processed,
                                      UUID offerAttemptId,
                                      RideOfferStatus status,
                                      Instant respondedAt,
                                      boolean idempotent,
                                      String errorCode) {
        private static DriverOfferResponse success(RideOfferResponseResult result) {
            return new DriverOfferResponse(true, result.offerAttemptId(), result.status(),
                    result.respondedAt(), result.idempotent(), null);
        }
    }
}
