package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.model.RideCategory;

import java.util.Optional;
import java.util.UUID;

/** Resolves the current, eligible driver's authenticated principal for private WebSocket delivery. */
public interface DriverOfferRecipientQuery {
    Optional<String> findEligiblePrincipal(UUID driverId, RideCategory category);
}
