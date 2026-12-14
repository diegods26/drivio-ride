package com.drivio.ride.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelRideRequest(
        @NotBlank(message = "Cancellation reason is required")
        @Size(max = 200, message = "Cancellation reason must have at most 200 characters")
        String reason
) {
}
