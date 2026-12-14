package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.RideOfferResponseResult;
import com.drivio.ride.domain.model.RideOfferDecision;

import java.util.UUID;

/** Accepts or declines an offer on behalf of the authenticated driver. */
public interface RespondToRideOfferUseCase {
    RideOfferResponseResult respond(UUID offerAttemptId, UUID authenticatedDriverId, RideOfferDecision decision);
}
