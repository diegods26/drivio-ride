package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.dto.PrepareRideOfferResult;

import java.util.UUID;

/** Prepares and persists at most one offer under a distributed matching-round lease. */
public interface PrepareNextRideOfferUseCase {
    PrepareRideOfferResult prepareNext(UUID rideId, UUID matchingRoundId, MatchingProcessingLease lease);
}
