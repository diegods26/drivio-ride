package com.drivio.ride.domain.service;

import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;

import java.math.BigDecimal;
import java.util.Objects;

public final class FareCalculator {

    private static final double EARTH_RADIUS_KILOMETERS = 6371.0088;
    private static final String ESTIMATE_METHOD = "STRAIGHT_LINE_FACTOR";

    private final Money baseFare;
    private final Money farePerKilometer;
    private final BigDecimal roadDistanceFactor;

    public FareCalculator(
            Money baseFare,
            Money farePerKilometer,
            BigDecimal roadDistanceFactor
    ) {
        this.baseFare = requireNonNegative(baseFare, "Base fare");
        this.farePerKilometer = requireNonNegative(farePerKilometer, "Fare per kilometer");
        this.roadDistanceFactor = Objects.requireNonNull(
                roadDistanceFactor, "Road distance factor is required"
        );
        if (roadDistanceFactor.compareTo(BigDecimal.ONE) < 0
                || roadDistanceFactor.compareTo(new BigDecimal("3.0")) > 0) {
            throw new IllegalArgumentException("Road distance factor is outside allowed range");
        }
        baseFare.add(farePerKilometer);
    }

    public FareEstimate estimate(RideRoute route) {
        Objects.requireNonNull(route, "Ride route is required");
        double directDistance = haversineKilometers(route);
        double estimatedDistance = directDistance * roadDistanceFactor.doubleValue();
        Money fare = baseFare.add(
                farePerKilometer.multiply(BigDecimal.valueOf(estimatedDistance))
        );
        return new FareEstimate(fare, estimatedDistance, ESTIMATE_METHOD);
    }

    private static double haversineKilometers(RideRoute route) {
        double originLatitude = Math.toRadians(route.origin().latitude());
        double destinationLatitude = Math.toRadians(route.destination().latitude());
        double latitudeDelta = destinationLatitude - originLatitude;
        double longitudeDelta = Math.toRadians(
                route.destination().longitude() - route.origin().longitude()
        );

        double haversine = Math.pow(Math.sin(latitudeDelta / 2.0), 2)
                + Math.cos(originLatitude) * Math.cos(destinationLatitude)
                * Math.pow(Math.sin(longitudeDelta / 2.0), 2);
        double centralAngle = 2.0 * Math.atan2(
                Math.sqrt(haversine), Math.sqrt(1.0 - haversine)
        );
        return EARTH_RADIUS_KILOMETERS * centralAngle;
    }

    private static Money requireNonNegative(Money money, String name) {
        Objects.requireNonNull(money, name + " is required");
        if (money.isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
        return money;
    }
}
