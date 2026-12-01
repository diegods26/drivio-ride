package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.CompleteRideCommand;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RideView;
import com.drivio.ride.application.port.in.ManageRideLifecycleUseCase;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.valueobject.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ManageRideLifecycleService implements ManageRideLifecycleUseCase {

    private final CurrentRideActorProvider actorProvider;
    private final RideRepository rideRepository;

    public ManageRideLifecycleService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository
    ) {
        this.actorProvider = actorProvider;
        this.rideRepository = rideRepository;
    }

    @Override
    @Transactional
    public RideView acceptRide(UUID rideId) {
        CurrentRideActor actor = requireDriver();
        Ride ride = getRide(rideId);
        rideRepository.findActiveByDriverId(actor.id()).ifPresent(existing -> {
            if (!existing.id().equals(rideId)) {
                throw new IllegalStateException("Driver already has an active ride");
            }
        });
        return toView(rideRepository.save(ride.accept(actor.id())));
    }

    @Override
    @Transactional
    public RideView markDriverArrived(UUID rideId) {
        UUID driverId = requireDriver().id();
        return toView(rideRepository.save(getRide(rideId).markDriverArrived(driverId)));
    }

    @Override
    @Transactional
    public RideView startRide(UUID rideId) {
        UUID driverId = requireDriver().id();
        return toView(rideRepository.save(getRide(rideId).start(driverId)));
    }

    @Override
    @Transactional
    public RideView completeRide(UUID rideId, CompleteRideCommand command) {
        UUID driverId = requireDriver().id();
        Ride ride = getRide(rideId);
        Money finalFare = new Money(command.finalFare(), ride.fareEstimate().fare().currency());
        return toView(rideRepository.save(ride.complete(driverId, finalFare)));
    }

    private CurrentRideActor requireDriver() {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        if (actor.type() != RideActorType.DRIVER) {
            throw new SecurityException("Only drivers can perform this operation");
        }
        return actor;
    }

    private Ride getRide(UUID rideId) {
        return rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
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
                ride.updatedAt()
        );
    }
}
