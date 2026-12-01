package com.drivio.ride.application.port.out;

import java.util.List;
import java.util.UUID;

public interface RideMatchingStore {

    List<UUID> findNearbyDriverIds(double latitude, double longitude, double radiusKm, int limit);

    boolean createOffer(UUID rideId, UUID driverId);

    boolean hasOffer(UUID rideId, UUID driverId);

    List<UUID> findOfferRideIds(UUID driverId);

    void revokeOffer(UUID rideId, UUID driverId);
}
