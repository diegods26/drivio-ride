package com.drivio.ride.domain.valueobject;

import java.util.Objects;

public record RideRoute(Coordinate origin, Coordinate destination) {

    public RideRoute {
        Objects.requireNonNull(origin, "Origin is required");
        Objects.requireNonNull(destination, "Destination is required");
    }
}
