package com.drivio.ride.application;

import com.drivio.ride.application.dto.CancelRideCommand;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RequestRideCommand;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.ManageRidesService;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.FareCalculator;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ManageRidesServiceTest {

    private final UUID passengerId = UUID.randomUUID();
    private CurrentRideActorProvider actorProvider;
    private RideRepository rideRepository;
    private ManageRidesService service;

    @BeforeEach
    void setUp() {
        actorProvider = mock(CurrentRideActorProvider.class);
        rideRepository = mock(RideRepository.class);
        FareCalculator fareCalculator = new FareCalculator(
                Money.brl("5.00"), Money.brl("2.50"), new BigDecimal("1.25")
        );
        service = new ManageRidesService(actorProvider, rideRepository, fareCalculator);
        when(actorProvider.requireCurrentActor())
                .thenReturn(new CurrentRideActor(passengerId, RideActorType.PASSENGER));
        when(rideRepository.findActiveByPassengerId(passengerId)).thenReturn(Optional.empty());
        when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldRequestRideForAuthenticatedPassengerAndPersistFareSnapshot() {
        var result = service.requestRide(new RequestRideCommand(
                -23.5505, -46.6333, -23.5610, -46.6550
        ));

        assertThat(result.passengerId()).isEqualTo(passengerId);
        assertThat(result.status()).isEqualTo(RideStatus.REQUESTED);
        assertThat(result.fareEstimate()).isNotNull();
        verify(rideRepository).save(any(Ride.class));
    }

    @Test
    void shouldPersistSelectedCategoryAndCalculateFareUsingItsServerOwnedRate() {
        service.requestRide(new RequestRideCommand(
                -23.5505, -46.6333, -23.5610, -46.6550, RideCategory.PREMIUM
        ));

        verify(rideRepository).save(argThat(ride ->
                ride.category() == RideCategory.PREMIUM
                        && ride.fareEstimate().method().equals("CATEGORY_PRICE_STRAIGHT_LINE_FACTOR")
                        && ride.fareEstimate().fare().amount().signum() > 0
        ));
    }

    @Test
    void shouldRejectSecondActiveRideForPassenger() {
        Ride existing = Ride.request(
                passengerId,
                new RideRoute(
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.55, -46.63),
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.56, -46.64)
                ),
                new FareEstimate(Money.brl("12.00"), 2.0, "TEST")
        );
        when(rideRepository.findActiveByPassengerId(passengerId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.requestRide(new RequestRideCommand(
                -23.5505, -46.6333, -23.5610, -46.6550
        ))).isInstanceOf(IllegalStateException.class);

        verify(rideRepository, never()).save(any(Ride.class));
    }

    @Test
    void shouldOnlyExposeRideToItsPassengerOrAssignedDriver() {
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.55, -46.63),
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.56, -46.64)
                ),
                new FareEstimate(Money.brl("12.00"), 2.0, "TEST")
        ).beginMatching().offerTo(driverId);
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(UUID.randomUUID(), RideActorType.PASSENGER)
        );

        assertThatThrownBy(() -> service.getRide(ride.id()))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void shouldCancelOnlyThroughRideOwner() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.55, -46.63),
                        new com.drivio.ride.domain.valueobject.Coordinate(-23.56, -46.64)
                ),
                new FareEstimate(Money.brl("12.00"), 2.0, "TEST")
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));

        var cancelled = service.cancelRide(ride.id(), new CancelRideCommand("Changed plans"));

        assertThat(cancelled.status()).isEqualTo(RideStatus.CANCELLED);
        verify(rideRepository).save(argThat(saved ->
                saved.id().equals(ride.id()) && saved.status() == RideStatus.CANCELLED
        ));
    }
}
