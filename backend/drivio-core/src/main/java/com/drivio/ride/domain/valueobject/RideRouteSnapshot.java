package com.drivio.ride.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable route data captured when a driver-specific ride offer is created.
 * The billable distance includes both legs, while the duration used for the
 * trip-time surcharge includes only the passenger trip (pickup to destination).
 */
public record RideRouteSnapshot(
        UUID driverId,
        Coordinate driverLocationAtOffer,
        Coordinate pickup,
        Coordinate destination,
        RouteEstimate driverToPickup,
        RouteEstimate pickupToDestination,
        Instant capturedAt
) {

    private static final BigDecimal METERS_PER_KILOMETER = BigDecimal.valueOf(1_000);

    public RideRouteSnapshot {
        Objects.requireNonNull(driverId, "Driver id is required");
        Objects.requireNonNull(driverLocationAtOffer, "Driver location at offer creation is required");
        Objects.requireNonNull(pickup, "Pickup coordinate is required");
        Objects.requireNonNull(destination, "Destination coordinate is required");
        Objects.requireNonNull(driverToPickup, "Driver-to-pickup route is required");
        Objects.requireNonNull(pickupToDestination, "Pickup-to-destination route is required");
        Objects.requireNonNull(capturedAt, "Snapshot capture time is required");

        if (!Double.isFinite(driverToPickup.distanceMeters() + pickupToDestination.distanceMeters())) {
            throw new IllegalArgumentException("Combined route distance must be finite");
        }
    }

    /** Total distance charged to the passenger: approach leg plus passenger trip. */
    public double billableDistanceMeters() {
        return driverToPickup.distanceMeters() + pickupToDestination.distanceMeters();
    }

    /** Total billable distance in kilometers, retaining meter precision (3 decimals). */
    public BigDecimal billableDistanceKilometers() {
        return BigDecimal.valueOf(billableDistanceMeters())
                .divide(METERS_PER_KILOMETER, 3, RoundingMode.HALF_UP);
    }

    /** Duration of the driver approach; exposed for operational estimates only. */
    public Duration driverApproachDuration() {
        return toDuration(driverToPickup.durationSeconds());
    }

    /** Only this duration participates in the trip-time surcharge calculation. */
    public Duration estimatedPassengerTripDuration() {
        return toDuration(pickupToDestination.durationSeconds());
    }

    private static Duration toDuration(double seconds) {
        if (!Double.isFinite(seconds) || seconds > Long.MAX_VALUE / 1_000.0) {
            throw new IllegalStateException("Route duration is outside the supported range");
        }
        return Duration.ofMillis(Math.round(seconds * 1_000.0));
    }
}
