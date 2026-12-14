package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.PrepareRideOfferResult;

import java.util.UUID;

/** Prepares and persists the next driver-specific offer, without starting its response TTL. */
public interface PrepareNextRideOfferUseCase {
    PrepareRideOfferResult prepareNext(UUID rideId, UUID matchingRoundId);
}
