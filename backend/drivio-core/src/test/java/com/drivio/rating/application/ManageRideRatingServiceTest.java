package com.drivio.rating.application;

import com.drivio.rating.application.dto.CreateRideRatingCommand;
import com.drivio.rating.application.port.out.RideRatingRepository;
import com.drivio.rating.application.usecase.ManageRideRatingService;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ManageRideRatingServiceTest {

    private UUID passengerId;
    private UUID driverId;
    private CurrentRideActorProvider actorProvider;
    private RideRepository rideRepository;
    private RideRatingRepository ratingRepository;
    private ManageRideRatingService service;

    @BeforeEach
    void setUp() {
        passengerId = UUID.randomUUID();
        driverId = UUID.randomUUID();
        actorProvider = mock(CurrentRideActorProvider.class);
        rideRepository = mock(RideRepository.class);
        ratingRepository = mock(RideRatingRepository.class);
        service = new ManageRideRatingService(actorProvider, rideRepository, ratingRepository);
        when(ratingRepository.findByRideIdAndAuthorId(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    void passengerShouldRateAssignedDriverAfterCompletion() {
        Ride ride = completedRide();
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(passengerId, RideActorType.PASSENGER)
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(ratingRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.create(ride.id(), new CreateRideRatingCommand(5, "Excelente"));

        assertThat(result.score()).isEqualTo(5);
        assertThat(result.targetId()).isEqualTo(driverId);
    }

    @Test
    void shouldRejectRatingForIncompleteRide() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE")
        );
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(passengerId, RideActorType.PASSENGER)
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> service.create(
                ride.id(), new CreateRideRatingCommand(5, null)
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("completed");
    }

    @Test
    void shouldRejectDuplicateRatingByAuthor() {
        Ride ride = completedRide();
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(passengerId, RideActorType.PASSENGER)
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(ratingRepository.findByRideIdAndAuthorId(ride.id(), passengerId))
                .thenReturn(Optional.of(com.drivio.rating.domain.RideRating.create(
                        ride.id(), passengerId, driverId,
                        com.drivio.rating.domain.RatingActor.PASSENGER, 5, null
                )));

        assertThatThrownBy(() -> service.create(
                ride.id(), new CreateRideRatingCommand(5, null)
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already rated");
    }

    private Ride completedRide() {
        return Ride.request(
                passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId).accept(driverId)
                .markDriverArrived(driverId).start(driverId)
                .complete(driverId, Money.brl("27.50"));
    }
}
