package com.drivio.ride.application.port.in;

import java.util.UUID;

/** Dispatches a previously persisted offer attempt to its intended driver. */
public interface DeliverRideOfferUseCase {
    boolean deliver(UUID offerAttemptId, UUID expectedRideId,
                     UUID expectedMatchingRoundId, UUID expectedDriverId);
}
