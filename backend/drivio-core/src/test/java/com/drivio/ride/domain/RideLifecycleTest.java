package com.drivio.ride.domain;

import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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
