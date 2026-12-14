package com.drivio.ride.domain;

import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RideLifecycleTest {

    private static final FareEstimate ESTIMATED_FARE = new FareEstimate(
            Money.brl("25.50"), 8.2, "TEST_ESTIMATE"
    );
    private static final RideRoute ROUTE = new RideRoute(
            new Coordinate(-23.5505, -46.6333),
            new Coordinate(-23.5610, -46.6550)
    );

    @Test
    void shouldRequireEveryIntermediateStateBeforeCompletion() {
        UUID passengerId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(passengerId, ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(driverId)
                .accept(driverId)
                .markDriverArrived(driverId)
                .start(driverId)
                .complete(driverId, Money.brl("27.00"));

        assertThat(ride.status()).isEqualTo(RideStatus.COMPLETED);
        assertThat(ride.driverId()).isEqualTo(driverId);
        assertThat(ride.actualFare()).isEqualTo(Money.brl("27.00"));
    }

    @Test
    void shouldRejectStartBeforeDriverArrival() {
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(UUID.randomUUID(), ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(driverId)
                .accept(driverId);

        assertThatThrownBy(() -> ride.start(driverId))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectCompletionBeforeTripStarts() {
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(UUID.randomUUID(), ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(driverId)
                .accept(driverId)
                .markDriverArrived(driverId);

        assertThatThrownBy(() -> ride.complete(driverId, Money.brl("27.00")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectWrongDriverAcceptingOffer() {
        Ride ride = Ride.request(UUID.randomUUID(), ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(UUID.randomUUID());

        assertThatThrownBy(() -> ride.accept(UUID.randomUUID()))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void shouldAllowPassengerToCancelOnlyBeforeTripStarts() {
        UUID passengerId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(passengerId, ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(driverId)
                .accept(driverId);

        Ride cancelled = ride.cancelByPassenger(passengerId, "Changed plans");

        assertThat(cancelled.status()).isEqualTo(RideStatus.CANCELLED);
        assertThatThrownBy(() -> cancelled.beginMatching())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldNotAllowPassengerToCancelAnotherPassengersRide() {
        UUID passengerId = UUID.randomUUID();
        Ride ride = Ride.request(passengerId, ROUTE, ESTIMATED_FARE);

        assertThatThrownBy(() -> ride.cancelByPassenger(UUID.randomUUID(), "reason"))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void shouldRecordArrivalStartAndCompletionInstantsFromBackendEvents() {
        Instant requestedAt = Instant.parse("2026-12-04T10:00:00Z");
        Instant matchingAt = Instant.parse("2026-12-04T10:01:00Z");
        Instant offeredAt = Instant.parse("2026-12-04T10:02:00Z");
        Instant acceptedAt = Instant.parse("2026-12-04T10:03:00Z");
        Instant arrivedAt = Instant.parse("2026-12-04T10:10:00Z");
        Instant startedAt = Instant.parse("2026-12-04T10:12:00Z");
        Instant completedAt = Instant.parse("2026-12-04T10:42:00Z");
        UUID passengerId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();

        Ride completed = Ride.request(passengerId, ROUTE, ESTIMATED_FARE, requestedAt)
                .beginMatching(matchingAt)
                .offerTo(driverId, offeredAt)
                .accept(driverId, acceptedAt)
                .markDriverArrived(driverId, arrivedAt)
                .start(driverId, startedAt)
                .complete(driverId, Money.brl("27.00"), completedAt);

        assertThat(completed.driverArrivedAt()).isEqualTo(arrivedAt);
        assertThat(completed.startedAt()).isEqualTo(startedAt);
        assertThat(completed.completedAt()).isEqualTo(completedAt);
        assertThat(completed.updatedAt()).isEqualTo(completedAt);
    }

    @Test
    void shouldRejectLifecycleTimestampsThatMoveBackwards() {
        Instant requestedAt = Instant.parse("2026-12-04T10:00:00Z");
        UUID driverId = UUID.randomUUID();
        Ride arrived = Ride.request(UUID.randomUUID(), ROUTE, ESTIMATED_FARE, requestedAt)
                .beginMatching(requestedAt.plusSeconds(1))
                .offerTo(driverId, requestedAt.plusSeconds(2))
                .accept(driverId, requestedAt.plusSeconds(3))
                .markDriverArrived(driverId, requestedAt.plusSeconds(10));

        assertThatThrownBy(() -> arrived.start(driverId, requestedAt.plusSeconds(9)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("before driver arrival");
    }

    @Test
    void shouldRejectNegativeActualFare() {
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(UUID.randomUUID(), ROUTE, ESTIMATED_FARE)
                .beginMatching()
                .offerTo(driverId)
                .accept(driverId)
                .markDriverArrived(driverId)
                .start(driverId);

        assertThatThrownBy(() -> ride.complete(driverId, Money.brl("-1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
