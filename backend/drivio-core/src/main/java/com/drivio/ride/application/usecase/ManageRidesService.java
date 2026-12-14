package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.CancelRideCommand;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RequestRideCommand;
import com.drivio.ride.application.dto.RideView;
import com.drivio.ride.application.port.in.ManageRidesUseCase;
import com.drivio.ride.application.port.in.StartRideMatchingUseCase;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.service.FareCalculator;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class ManageRidesService implements ManageRidesUseCase {

    private final CurrentRideActorProvider currentRideActorProvider;
    private final RideRepository rideRepository;
    private final FareCalculator fareCalculator;
    private final StartRideMatchingUseCase startRideMatchingUseCase;
    private final Clock clock;

    public ManageRidesService(
            CurrentRideActorProvider currentRideActorProvider,
            RideRepository rideRepository,
            FareCalculator fareCalculator
    ) {
        this(currentRideActorProvider, rideRepository, fareCalculator, null, Clock.systemUTC());
    }

    public ManageRidesService(
            CurrentRideActorProvider currentRideActorProvider,
            RideRepository rideRepository,
            FareCalculator fareCalculator,
            StartRideMatchingUseCase startRideMatchingUseCase
    ) {
        this(currentRideActorProvider, rideRepository, fareCalculator, startRideMatchingUseCase, Clock.systemUTC());
    }

    @Autowired
    public ManageRidesService(
            CurrentRideActorProvider currentRideActorProvider,
            RideRepository rideRepository,
            FareCalculator fareCalculator,
            StartRideMatchingUseCase startRideMatchingUseCase,
            Clock clock
    ) {
        this.currentRideActorProvider = currentRideActorProvider;
        this.rideRepository = rideRepository;
        this.fareCalculator = fareCalculator;
        this.startRideMatchingUseCase = startRideMatchingUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RideView requestRide(RequestRideCommand command) {
        CurrentRideActor actor = requirePassenger();
        rideRepository.findActiveByPassengerId(actor.id()).ifPresent(existing -> {
            throw new IllegalStateException("Passenger already has an active ride");
        });
        RideRoute route = new RideRoute(
                new Coordinate(command.originLatitude(), command.originLongitude()),
                new Coordinate(command.destinationLatitude(), command.destinationLongitude())
        );
        Ride ride = Ride.request(actor.id(), command.category(), route,
                fareCalculator.estimate(route, command.category()), clock.instant());
        Ride saved = rideRepository.save(ride);
        return toView(startRideMatchingUseCase == null ? saved : startRideMatchingUseCase.startMatching(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public RideView getRide(UUID rideId) {
        CurrentRideActor actor = currentRideActorProvider.requireCurrentActor();
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
        requireParticipant(ride, actor);
        return toView(ride);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RideView> getRideHistory() {
        CurrentRideActor actor = currentRideActorProvider.requireCurrentActor();
        return rideRepository.findHistory(
                        actor.id(), actor.type() == RideActorType.PASSENGER
                ).stream()
                .map(ManageRidesService::toView)
                .toList();
    }

    @Override
    @Transactional
    public RideView cancelRide(UUID rideId, CancelRideCommand command) {
        CurrentRideActor actor = currentRideActorProvider.requireCurrentActor();
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
        Ride cancelled = switch (actor.type()) {
            case PASSENGER -> ride.cancelByPassenger(actor.id(), command.reason(), clock.instant());
            case DRIVER -> ride.cancelByDriver(actor.id(), command.reason(), clock.instant());
            case ADMIN -> throw new SecurityException("Administrator cannot cancel a ride as a participant");
        };
        return toView(rideRepository.save(cancelled));
    }

    private CurrentRideActor requirePassenger() {
        CurrentRideActor actor = currentRideActorProvider.requireCurrentActor();
        if (actor.type() != RideActorType.PASSENGER) {
            throw new SecurityException("Only passengers can request rides");
        }
        return actor;
    }

    private static void requireParticipant(Ride ride, CurrentRideActor actor) {
        boolean passenger = actor.type() == RideActorType.PASSENGER
                && ride.passengerId().equals(actor.id());
        boolean driver = actor.type() == RideActorType.DRIVER
                && actor.id().equals(ride.driverId());
        if (!passenger && !driver) {
            throw new SecurityException("Only ride participants can access this ride");
        }
    }

    private static RideView toView(Ride ride) {
        return new RideView(
                ride.id(),
                ride.passengerId(),
                ride.driverId(),
                ride.status(),
                ride.route().origin().latitude(),
                ride.route().origin().longitude(),
                ride.route().destination().latitude(),
                ride.route().destination().longitude(),
                ride.fareEstimate(),
                ride.actualFare(),
                ride.createdAt(),
                ride.updatedAt(),
                ride.driverArrivedAt(),
                ride.startedAt(),
                ride.completedAt(),
                ride.category()
        );
    }
}
