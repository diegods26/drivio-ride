package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.dto.SubmitDriverLocationCommand;
import com.drivio.location.application.exception.LocationUpdateRejectedException;
import com.drivio.location.application.port.in.SubmitDriverLocationUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

import java.time.Instant;
import java.security.Principal;

@Controller
@Validated
public class DriverLocationWebSocketController {

    private final SubmitDriverLocationUseCase submitDriverLocationUseCase;

    public DriverLocationWebSocketController(
            SubmitDriverLocationUseCase submitDriverLocationUseCase
    ) {
        this.submitDriverLocationUseCase = submitDriverLocationUseCase;
    }

    @MessageMapping("/driver-location")
    @SendToUser("/queue/location-ack")
    public DriverLocationAcknowledgement updateLocation(
            Principal principal,
            @Valid @Payload DriverLocationMessage message
    ) {
        if (principal == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Authenticated STOMP principal is required"
            );
        }
        Instant acceptedAt = submitDriverLocationUseCase.submit(
                principal.getName(),
                new SubmitDriverLocationCommand(
                message.latitude(),
                message.longitude(),
                message.speedMetersPerSecond(),
                message.heading(),
                message.recordedAt()
                )
        );
        return new DriverLocationAcknowledgement(true, acceptedAt, null);
    }

    @MessageExceptionHandler(LocationUpdateRejectedException.class)
    @SendToUser("/queue/location-ack")
    public DriverLocationAcknowledgement handleRejectedUpdate() {
        return new DriverLocationAcknowledgement(false, null, "LOCATION_UPDATE_REJECTED");
    }

    public record DriverLocationMessage(
            @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            @DecimalMin("0.0") @DecimalMax("100.0") double speedMetersPerSecond,
            @DecimalMin("0.0") @DecimalMax("360.0") double heading,
            @NotNull Instant recordedAt
    ) {
    }

    public record DriverLocationAcknowledgement(
            boolean accepted,
            Instant recordedAt,
            String errorCode
    ) {
    }
}
