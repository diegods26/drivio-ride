package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.model.Ride;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideRepository {

    Optional<Ride> findById(UUID rideId);

    List<Ride> findHistory(UUID actorId, boolean passenger);

    Optional<Ride> findActiveByPassengerId(UUID passengerId);

    Optional<Ride> findActiveByDriverId(UUID driverId);

    Ride save(Ride ride);
}
