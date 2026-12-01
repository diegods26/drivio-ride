package com.drivio.ride.application.usecase;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.dto.RideLocationView;
import com.drivio.ride.application.exception.RideAccessDeniedException;
import com.drivio.ride.application.port.in.TrackRideLocationUseCase;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideLocationReader;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.model.RideStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TrackRideLocationService implements TrackRideLocationUseCase {

    private final CurrentRideActorProvider actorProvider;
    private final RideRepository rideRepository;
    private final RideLocationReader locationReader;

    public TrackRideLocationService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository,
            RideLocationReader locationReader
    ) {
        this.actorProvider = actorProvider;
        this.rideRepository = rideRepository;
        this.locationReader = locationReader;
    }

    @Override
    public RideLocationView getCurrentLocation(UUID rideId) {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));

        boolean isParticipant = actor.type() == RideActorType.PASSENGER
                && ride.passengerId().equals(actor.id())
                || actor.type() == RideActorType.DRIVER
                && actor.id().equals(ride.driverId());
        boolean isTrackable = ride.status() == RideStatus.ACCEPTED
                || ride.status() == RideStatus.DRIVER_ARRIVED
                || ride.status() == RideStatus.IN_PROGRESS;

        if (!isParticipant || !isTrackable) {
            throw new RideAccessDeniedException();
        }

        UUID driverId = ride.driverId();
        DriverLocationUpdate location = locationReader.findByDriverId(driverId)
                .orElseThrow(() -> new IllegalArgumentException("Location not available"));
        return new RideLocationView(
                location.latitude(),
                location.longitude(),
                location.speedMetersPerSecond(),
                location.heading(),
                location.recordedAt()
        );
    }
}
