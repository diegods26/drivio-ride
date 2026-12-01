package com.drivio.ride.application;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RideLocationView;
import com.drivio.ride.application.exception.RideAccessDeniedException;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideLocationReader;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.TrackRideLocationService;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrackRideLocationServiceTest {

    private final UUID passengerId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();
    private final UUID rideId = UUID.randomUUID();
    private CurrentRideActorProvider actorProvider;
    private RideRepository rideRepository;
    private RideLocationReader locationReader;
    private TrackRideLocationService service;

    @BeforeEach
    void setUp() {
        actorProvider = mock(CurrentRideActorProvider.class);
        rideRepository = mock(RideRepository.class);
        locationReader = mock(RideLocationReader.class);
        service = new TrackRideLocationService(actorProvider, rideRepository, locationReader);
    }

    @Test
    void shouldAllowPassengerOwnerToReadActiveRideLocation() {
        Ride ride = activeRide();
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(passengerId, RideActorType.PASSENGER)
        );
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));
        when(locationReader.findByDriverId(driverId)).thenReturn(Optional.of(
                new DriverLocationUpdate(
                        driverId, -23.5505, -46.6333, 8.0, 45.0, Instant.now()
                )
        ));

        RideLocationView location = service.getCurrentLocation(rideId);

        assertThat(location.latitude()).isEqualTo(-23.5505);
        assertThat(location.longitude()).isEqualTo(-46.6333);
    }

    @Test
    void shouldRejectPassengerOutsideRide() {
        Ride ride = activeRide();
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(UUID.randomUUID(), RideActorType.PASSENGER)
        );
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> service.getCurrentLocation(rideId))
                .isInstanceOf(RideAccessDeniedException.class);
    }

    @Test
    void shouldAllowAssignedDriverToReadActiveRideLocation() {
        Ride ride = activeRide();
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(driverId, RideActorType.DRIVER)
        );
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));
        when(locationReader.findByDriverId(driverId)).thenReturn(Optional.of(
                new DriverLocationUpdate(
                        driverId, -23.5505, -46.6333, 8.0, 45.0, Instant.now()
                )
        ));

        assertThat(service.getCurrentLocation(rideId)).isNotNull();
    }

    private Ride activeRide() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId).accept(driverId).markDriverArrived(driverId);

        return ride;
    }
}
