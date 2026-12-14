package com.drivio.ride.application.usecase;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.ride.application.dto.DriverDiscoveryResult;
import com.drivio.ride.application.dto.PrepareRideOfferResult;
import com.drivio.ride.application.port.in.DiscoverRideDriversUseCase;
import com.drivio.ride.application.port.in.PrepareNextRideOfferUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideLocationReader;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.port.out.RouteProvider;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/** Orchestrates Redis/OSRM reads outside the database transaction, then persists one offer atomically. */
@Service
public class PrepareNextRideOfferService implements PrepareNextRideOfferUseCase {

    private final DiscoverRideDriversUseCase discovery;
    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final RideLocationReader locationReader;
    private final RouteProvider routeProvider;
    private final CreateRideOfferAttemptService createOfferAttempt;
    private final Clock clock;

    public PrepareNextRideOfferService(
            DiscoverRideDriversUseCase discovery,
            RideRepository rideRepository,
            MatchingRoundRepository matchingRoundRepository,
            RideLocationReader locationReader,
            RouteProvider routeProvider,
            CreateRideOfferAttemptService createOfferAttempt,
            Clock clock
    ) {
        this.discovery = discovery;
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.locationReader = locationReader;
        this.routeProvider = routeProvider;
        this.createOfferAttempt = createOfferAttempt;
        this.clock = clock;
    }

    @Override
    public PrepareRideOfferResult prepareNext(UUID rideId, UUID matchingRoundId) {
        DriverDiscoveryResult discoveryResult = discovery.discover(rideId, matchingRoundId);
        if (discoveryResult.eligibleDriverIds().isEmpty()) {
            advanceDiscoveryCursor(matchingRoundId, discoveryResult);
            return new PrepareRideOfferResult(Optional.empty(), discoveryResult.scannedCandidateCount(),
                    discoveryResult.moreNearbyCandidatesAvailable());
        }

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride was not found"));
        MatchingRound round = matchingRoundRepository.findById(matchingRoundId)
                .orElseThrow(() -> new IllegalArgumentException("Matching round was not found"));

        for (UUID driverId : discoveryResult.eligibleDriverIds()) {
            Optional<DriverLocationUpdate> location = locationReader.findByDriverId(driverId);
            if (location.isEmpty()) continue;

            DriverLocationUpdate driverLocation = location.get();
            Coordinate driverCoordinate = new Coordinate(driverLocation.latitude(), driverLocation.longitude());
            var approach = routeProvider.estimateRoute(driverCoordinate, ride.route().origin());
            var passengerTrip = routeProvider.estimateRoute(ride.route().origin(), ride.route().destination());
            var capturedAt = clock.instant();
            RideRouteSnapshot snapshot = new RideRouteSnapshot(
                    driverId,
                    driverCoordinate,
                    ride.route().origin(),
                    ride.route().destination(),
                    approach,
                    passengerTrip,
                    capturedAt
            );
            var attempt = createOfferAttempt.create(rideId, round.id(), snapshot);
            advanceDiscoveryCursor(matchingRoundId, discoveryResult);
            return new PrepareRideOfferResult(Optional.of(attempt.id()), discoveryResult.scannedCandidateCount(),
                    discoveryResult.moreNearbyCandidatesAvailable());
        }

        advanceDiscoveryCursor(matchingRoundId, discoveryResult);
        return new PrepareRideOfferResult(Optional.empty(), discoveryResult.scannedCandidateCount(),
                discoveryResult.moreNearbyCandidatesAvailable());
    }

    private void advanceDiscoveryCursor(UUID matchingRoundId, DriverDiscoveryResult result) {
        if (result.scannedCandidateCount() == 0) return;
        if (!matchingRoundRepository.advanceCandidateScanOffset(matchingRoundId, result.scanOffset(),
                result.scannedCandidateCount())) {
            throw new IllegalStateException("Matching round discovery cursor changed concurrently; retry required");
        }
    }
}
