package com.drivio.ride.application.port.in;

import java.util.UUID;

/** Continues sequential driver discovery for an open matching round. */
public interface ContinueRideMatchingUseCase {
    void continueMatching(UUID rideId, UUID matchingRoundId);
}
