package com.drivio.ride.application;

import com.drivio.ride.application.dto.CompleteRideCommand;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.ManageRideLifecycleService;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ManageRideLifecycleServiceTest {

    private final UUID passengerId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();
    private CurrentRideActorProvider actorProvider;
    private RideRepository rideRepository;
    private ManageRideLifecycleService service;

    @BeforeEach
    void setUp() {
        actorProvider = mock(CurrentRideActorProvider.class);
        rideRepository = mock(RideRepository.class);
        service = new ManageRideLifecycleService(actorProvider, rideRepository);
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(driverId, RideActorType.DRIVER)
        );
        when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldExecuteFullLifecycleForAssignedDriver() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId);
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));

        var accepted = service.acceptRide(ride.id());
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(
                Ride.restore(
                        ride.id(), ride.passengerId(), ride.driverId(), accepted.status(),
                        ride.route(), ride.fareEstimate(), null, null,
                        ride.createdAt(), ride.updatedAt(), ride.version() + 1
                )
        ));
        var arrived = service.markDriverArrived(ride.id());

        assertThat(arrived.status()).isEqualTo(com.drivio.ride.domain.model.RideStatus.DRIVER_ARRIVED);
    }

    @Test
    void shouldRejectAcceptanceForDriverWithAnotherActiveRide() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId);
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(rideRepository.findActiveByDriverId(driverId)).thenReturn(Optional.of(
                Ride.request(
                        UUID.randomUUID(),
                        ride.route(),
                        ride.fareEstimate()
                ).beginMatching().offerTo(driverId)
        ));

        assertThatThrownBy(() -> service.acceptRide(ride.id()))
                .isInstanceOf(IllegalStateException.class);
        verify(rideRepository, never()).save(any(Ride.class));
    }

    @Test
    void shouldListOnlyLiveOffersForAuthenticatedDriver() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId);
        RideMatchingStore matchingStore = mock(RideMatchingStore.class);
        ManageRideLifecycleService matchingService = new ManageRideLifecycleService(
                actorProvider, rideRepository, matchingStore
        );
        when(matchingStore.findOfferRideIds(driverId)).thenReturn(List.of(ride.id()));
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(matchingStore.hasOffer(ride.id(), driverId)).thenReturn(true);

        assertThat(matchingService.getOffers()).hasSize(1);
        assertThat(matchingService.getOffers().getFirst().id()).isEqualTo(ride.id());
    }

    @Test
    void shouldRejectAcceptanceWithoutValidRedisOffer() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId);
        RideMatchingStore matchingStore = mock(RideMatchingStore.class);
        ManageRideLifecycleService matchingService = new ManageRideLifecycleService(
                actorProvider, rideRepository, matchingStore
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(matchingStore.hasOffer(ride.id(), driverId)).thenReturn(false);

        assertThatThrownBy(() -> matchingService.acceptRide(ride.id()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("offer expired");
        verify(rideRepository, never()).save(any(Ride.class));
    }

    @Test
    void shouldCompleteRideWithBRLFinalFare() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId).accept(driverId)
                .markDriverArrived(driverId).start(driverId);
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));

        var completed = service.completeRide(
                ride.id(),
                new CompleteRideCommand(new java.math.BigDecimal("27.50"))
        );

        assertThat(completed.status()).isEqualTo(com.drivio.ride.domain.model.RideStatus.COMPLETED);
        assertThat(completed.actualFare().amount()).isEqualByComparingTo("27.50");
    }
}
