package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.DriverDiscoveryResult;

import java.util.UUID;

/** Discovers eligible drivers for an open matching round without creating offers. */
public interface DiscoverRideDriversUseCase {
    DriverDiscoveryResult discover(UUID rideId, UUID matchingRoundId);
}
