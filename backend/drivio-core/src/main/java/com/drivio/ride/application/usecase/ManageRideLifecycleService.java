package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.CompleteRideCommand;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RideView;
import com.drivio.ride.application.port.in.ManageRideLifecycleUseCase;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.valueobject.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class ManageRideLifecycleService implements ManageRideLifecycleUseCase {

    private final CurrentRideActorProvider actorProvider;
    private final RideRepository rideRepository;
    private final RideMatchingStore matchingStore;
    private final Clock clock;

    public ManageRideLifecycleService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository
    ) {
        this(actorProvider, rideRepository, null, Clock.systemUTC());
    }

    public ManageRideLifecycleService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository,
            RideMatchingStore matchingStore
    ) {
        this(actorProvider, rideRepository, matchingStore, Clock.systemUTC());
    }

    @Autowired
    public ManageRideLifecycleService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository,
            RideMatchingStore matchingStore,
            Clock clock
    ) {
        this.actorProvider = actorProvider;
        this.rideRepository = rideRepository;
        this.matchingStore = matchingStore;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RideView> getOffers() {
        UUID driverId = requireDriver().id();
        if (matchingStore == null) {
            return List.of();
        }
        return matchingStore.findOfferRideIds(driverId).stream()
                .map(rideRepository::findById)
                .flatMap(java.util.Optional::stream)
                .filter(ride -> ride.driverId() != null)
                .filter(ride -> ride.driverId().equals(driverId))
                .filter(ride -> matchingStore.hasOffer(ride.id(), driverId))
                .filter(ride -> ride.status() == com.drivio.ride.domain.model.RideStatus.MATCHING)
                .map(ManageRideLifecycleService::toView)
                .toList();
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
        if (matchingStore != null && !matchingStore.hasOffer(rideId, actor.id())) {
            throw new IllegalStateException("Ride offer expired or does not belong to this driver");
        }
        Ride accepted = rideRepository.save(ride.accept(actor.id(), clock.instant()));
        if (matchingStore != null) {
            matchingStore.revokeOffer(rideId, actor.id());
        }
        return toView(accepted);
    }

    @Override
    @Transactional
    public RideView markDriverArrived(UUID rideId) {
        UUID driverId = requireDriver().id();
        return toView(rideRepository.save(getRide(rideId).markDriverArrived(driverId, clock.instant())));
    }

    @Override
    @Transactional
    public RideView startRide(UUID rideId) {
        UUID driverId = requireDriver().id();
        return toView(rideRepository.save(getRide(rideId).start(driverId, clock.instant())));
    }

    @Override
    @Transactional
    public RideView completeRide(UUID rideId, CompleteRideCommand command) {
        UUID driverId = requireDriver().id();
        Ride ride = getRide(rideId);
        Money finalFare = new Money(command.finalFare(), ride.fareEstimate().fare().currency());
        return toView(rideRepository.save(ride.complete(driverId, finalFare, clock.instant())));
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
                ride.updatedAt(),
                ride.driverArrivedAt(),
                ride.startedAt(),
                ride.completedAt(),
                ride.category()
        );
    }
}
