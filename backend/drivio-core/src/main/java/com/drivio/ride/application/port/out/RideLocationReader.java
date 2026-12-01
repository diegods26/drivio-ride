package com.drivio.ride.application.port.out;

import com.drivio.location.application.dto.DriverLocationUpdate;

import java.util.Optional;
import java.util.UUID;

public interface RideLocationReader {

    Optional<DriverLocationUpdate> findByDriverId(UUID driverId);
}
