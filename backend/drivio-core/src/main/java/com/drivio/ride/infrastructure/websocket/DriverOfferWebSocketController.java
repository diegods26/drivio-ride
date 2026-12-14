package com.drivio.ride.infrastructure.websocket;

import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.ride.application.dto.OfferDeliveryAcknowledgementResult;
import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.port.in.AcknowledgeRideOfferDeliveryUseCase;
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

/** Receives authenticated device acknowledgements for private driver offers. */
@Controller
@Validated
public class DriverOfferWebSocketController {

    private final CurrentOnlineDriverProvider currentOnlineDriverProvider;
    private final AcknowledgeRideOfferDeliveryUseCase acknowledgeUseCase;

    public DriverOfferWebSocketController(
            CurrentOnlineDriverProvider currentOnlineDriverProvider,
            AcknowledgeRideOfferDeliveryUseCase acknowledgeUseCase
    ) {
        this.currentOnlineDriverProvider = currentOnlineDriverProvider;
        this.acknowledgeUseCase = acknowledgeUseCase;
    }

    @MessageMapping("/driver-offers/ack")
    @SendToUser("/queue/driver-offers/ack")
    public DriverOfferAcknowledgement acknowledge(
            Principal principal,
            @Valid @Payload DriverOfferAcknowledgementRequest request
    ) {
        if (principal == null) {
            throw new AccessDeniedException("Authenticated driver principal is required");
        }
        UUID driverId = currentOnlineDriverProvider.requireCurrentOnlineDriver(principal.getName());
        OfferDeliveryAcknowledgementResult result = acknowledgeUseCase.acknowledge(
                request.offerAttemptId(), driverId);
        return DriverOfferAcknowledgement.success(result);
    }

    @MessageExceptionHandler(RideOfferAcknowledgementRejectedException.class)
    @SendToUser("/queue/driver-offers/ack")
    public DriverOfferAcknowledgement handleRejectedAcknowledgement(
            RideOfferAcknowledgementRejectedException exception
    ) {
        return new DriverOfferAcknowledgement(
                false, null, null, null, exception.errorCode());
    }

    public record DriverOfferAcknowledgementRequest(@NotNull UUID offerAttemptId) {
    }

    public record DriverOfferAcknowledgement(
            boolean acknowledged,
            UUID offerAttemptId,
            Instant deliveredAt,
            Instant expiresAt,
            String errorCode
    ) {
        private static DriverOfferAcknowledgement success(OfferDeliveryAcknowledgementResult result) {
            return new DriverOfferAcknowledgement(true, result.offerAttemptId(),
                    result.deliveredAt(), result.expiresAt(), null);
        }
    }
}
