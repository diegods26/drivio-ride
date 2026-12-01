package com.drivio.ride.application.usecase;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverProfile;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class MatchRideService {

    private static final double DEFAULT_RADIUS_KM = 5.0;
    private static final int DEFAULT_LIMIT = 10;

    private final RideRepository rideRepository;
    private final DriverRepository driverRepository;
    private final RideMatchingStore matchingStore;
    private final Clock clock;

    @Autowired
    public MatchRideService(
            RideRepository rideRepository,
            DriverRepository driverRepository,
            RideMatchingStore matchingStore
    ) {
        this(rideRepository, driverRepository, matchingStore, Clock.systemUTC());
    }

    MatchRideService(
            RideRepository rideRepository,
            DriverRepository driverRepository,
            RideMatchingStore matchingStore,
            Clock clock
    ) {
        this.rideRepository = rideRepository;
        this.driverRepository = driverRepository;
        this.matchingStore = matchingStore;
        this.clock = clock;
    }

    public Ride match(Ride requestedRide) {
        Ride matchingRide = rideRepository.save(requestedRide.beginMatching());
        for (UUID driverId : matchingStore.findNearbyDriverIds(
                matchingRide.route().origin().latitude(),
                matchingRide.route().origin().longitude(),
                DEFAULT_RADIUS_KM,
                DEFAULT_LIMIT
        )) {
            if (!isEligible(driverId)) {
                continue;
            }
            if (matchingStore.createOffer(matchingRide.id(), driverId)) {
                return rideRepository.save(matchingRide.offerTo(driverId));
            }
        }
        return matchingRide;
    }

    private boolean isEligible(UUID driverId) {
        DriverProfile profile = driverRepository.findProfile(driverId).orElse(null);
        if (profile == null || !profile.online()) {
            return false;
        }
        boolean hasActiveVehicle = driverRepository.findVehicles(driverId).stream()
                .anyMatch(vehicle -> vehicle.isActive() && vehicle.driverId().equals(driverId));
        return profile.canGoOnline(hasActiveVehicle, LocalDate.now(clock));
    }
}
