package com.drivio.ride.application.dto;

public record RequestRideCommand(
        double originLatitude,
        double originLongitude,
        double destinationLatitude,
        double destinationLongitude
) {
}
