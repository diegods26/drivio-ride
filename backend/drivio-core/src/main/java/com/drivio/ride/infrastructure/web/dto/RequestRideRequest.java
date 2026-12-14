package com.drivio.ride.infrastructure.web.dto;

import com.drivio.ride.domain.model.RideCategory;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record RequestRideRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double originLatitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double originLongitude,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double destinationLatitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double destinationLongitude,
        RideCategory category
) {
    public RequestRideRequest {
        if (category == null) category = RideCategory.STANDARD;
    }

    public RequestRideRequest(Double originLatitude, Double originLongitude,
                              Double destinationLatitude, Double destinationLongitude) {
        this(originLatitude, originLongitude, destinationLatitude, destinationLongitude, RideCategory.STANDARD);
    }
}
