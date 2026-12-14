package com.drivio.ride.application.dto;

import com.drivio.ride.domain.model.RideCategory;

public record RequestRideCommand(
        double originLatitude,
        double originLongitude,
        double destinationLatitude,
        double destinationLongitude,
        RideCategory category
) {
    public RequestRideCommand(double originLatitude, double originLongitude,
                              double destinationLatitude, double destinationLongitude) {
        this(originLatitude, originLongitude, destinationLatitude, destinationLongitude, RideCategory.STANDARD);
    }

    public RequestRideCommand {
        if (category == null) throw new IllegalArgumentException("Ride category is required");
    }
}
