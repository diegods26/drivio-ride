package com.drivio.ride.application.port.out;

import java.util.List;
import java.util.UUID;

public interface RideMatchingStore {

    /** Returns every driver in the radius, ordered by distance, for one-time durable snapshot creation. */
    List<UUID> findNearbyDriverIdsWithinRadius(double latitude, double longitude, double radiusKm);

    boolean createOffer(UUID rideId, UUID driverId);

    boolean hasOffer(UUID rideId, UUID driverId);

    List<UUID> findOfferRideIds(UUID driverId);

    void revokeOffer(UUID rideId, UUID driverId);
}
