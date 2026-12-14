package com.drivio.ride.domain;

import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RideRouteSnapshotTest {

    private static final UUID DRIVER_ID = UUID.fromString("c0a80101-0000-0000-0000-000000000001");
    private static final Instant CAPTURED_AT = Instant.parse("2026-12-04T17:00:00Z");

    @Test
    void shouldSumApproachAndPassengerTripDistancesForBilling() {
        RideRouteSnapshot snapshot = snapshot(
                new RouteEstimate(3_000, 600, "approach-polyline"),
                new RouteEstimate(7_000, 1_200, "trip-polyline")
        );

        assertEquals(10_000, snapshot.billableDistanceMeters());
        assertEquals(new BigDecimal("10.000"), snapshot.billableDistanceKilometers());
    }

    @Test
    void shouldUseOnlyPassengerTripDurationForDurationSurcharge() {
        RideRouteSnapshot snapshot = snapshot(
                new RouteEstimate(3_000, 900, "approach-polyline"),
                new RouteEstimate(7_000, 1_200, "trip-polyline")
        );

        assertEquals(Duration.ofMinutes(15), snapshot.driverApproachDuration());
        assertEquals(Duration.ofMinutes(20), snapshot.estimatedPassengerTripDuration());
    }

    @Test
    void shouldPreserveDriverLocationAndCaptureTimeAsOfferSnapshot() {
        Coordinate driverLocation = new Coordinate(-23.5505, -46.6333);
        RideRouteSnapshot snapshot = new RideRouteSnapshot(
                DRIVER_ID,
                driverLocation,
                new Coordinate(-23.5600, -46.6500),
                new Coordinate(-23.5700, -46.6600),
                new RouteEstimate(1_500, 300, "approach"),
                new RouteEstimate(2_500, 600, "trip"),
                CAPTURED_AT
        );

        assertEquals(driverLocation, snapshot.driverLocationAtOffer());
        assertEquals(CAPTURED_AT, snapshot.capturedAt());
        assertEquals(DRIVER_ID, snapshot.driverId());
    }

    @Test
    void shouldRejectMissingRouteSnapshotData() {
        assertThrows(NullPointerException.class, () -> new RideRouteSnapshot(
                DRIVER_ID, null, new Coordinate(0, 0), new Coordinate(1, 1),
                new RouteEstimate(1_000, 60, "approach"),
                new RouteEstimate(1_000, 60, "trip"), CAPTURED_AT
        ));
    }

    private static RideRouteSnapshot snapshot(RouteEstimate approach, RouteEstimate trip) {
        return new RideRouteSnapshot(
                DRIVER_ID,
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5600, -46.6500),
                new Coordinate(-23.5700, -46.6600),
                approach,
                trip,
                CAPTURED_AT
        );
    }
}
