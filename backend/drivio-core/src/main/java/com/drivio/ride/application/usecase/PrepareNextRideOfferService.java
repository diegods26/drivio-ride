package com.drivio.ride.application.usecase;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.ride.application.dto.DriverDiscoveryResult;
import com.drivio.ride.application.dto.MatchingProcessingLease;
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
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Redis/OSRM work stays outside DB transactions; every durable write is fenced. */
@Service
public class PrepareNextRideOfferService implements PrepareNextRideOfferUseCase {
    private static final Duration PROCESSING_LEASE = Duration.ofMinutes(2);

    private final DiscoverRideDriversUseCase discovery;
    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final RideLocationReader locationReader;
    private final RouteProvider routeProvider;
    private final CreateRideOfferAttemptService createOfferAttempt;
    private final Clock clock;

    public PrepareNextRideOfferService(DiscoverRideDriversUseCase discovery, RideRepository rideRepository,
            MatchingRoundRepository matchingRoundRepository, RideLocationReader locationReader,
            RouteProvider routeProvider, CreateRideOfferAttemptService createOfferAttempt, Clock clock) {
        this.discovery = discovery;
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.locationReader = locationReader;
        this.routeProvider = routeProvider;
        this.createOfferAttempt = createOfferAttempt;
        this.clock = clock;
    }

    @Override
    public PrepareRideOfferResult prepareNext(UUID rideId, UUID matchingRoundId, MatchingProcessingLease lease) {
        renewOrFail(lease);
        DriverDiscoveryResult discoveryResult = discovery.discover(rideId, matchingRoundId);
        if (discoveryResult.eligibleDriverIds().isEmpty()) {
            advanceDiscoveryCursor(lease, discoveryResult);
            return new PrepareRideOfferResult(Optional.empty(), discoveryResult.scannedCandidateCount(),
                    discoveryResult.moreNearbyCandidatesAvailable());
        }

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride was not found"));
        MatchingRound round = matchingRoundRepository.findById(matchingRoundId)
                .orElseThrow(() -> new IllegalArgumentException("Matching round was not found"));

        for (UUID driverId : discoveryResult.eligibleDriverIds()) {
            renewOrFail(lease);
            Optional<DriverLocationUpdate> location = locationReader.findByDriverId(driverId);
            if (location.isEmpty()) continue;

            DriverLocationUpdate driverLocation = location.get();
            Coordinate driverCoordinate = new Coordinate(driverLocation.latitude(), driverLocation.longitude());
            renewOrFail(lease);
            var approach = routeProvider.estimateRoute(driverCoordinate, ride.route().origin());
            renewOrFail(lease);
            var passengerTrip = routeProvider.estimateRoute(ride.route().origin(), ride.route().destination());
            var capturedAt = clock.instant();
            RideRouteSnapshot snapshot = new RideRouteSnapshot(driverId, driverCoordinate,
                    ride.route().origin(), ride.route().destination(), approach, passengerTrip, capturedAt);
            // Offer row, outbox event and scan cursor are committed atomically under the same fence.
            var attempt = createOfferAttempt.create(rideId, round.id(), snapshot, lease,
                    discoveryResult.scanOffset(), discoveryResult.scannedCandidateCount());
            return new PrepareRideOfferResult(Optional.of(attempt.id()), discoveryResult.scannedCandidateCount(),
                    discoveryResult.moreNearbyCandidatesAvailable());
        }

        advanceDiscoveryCursor(lease, discoveryResult);
        return new PrepareRideOfferResult(Optional.empty(), discoveryResult.scannedCandidateCount(),
                discoveryResult.moreNearbyCandidatesAvailable());
    }

    private void renewOrFail(MatchingProcessingLease lease) {
        if (!matchingRoundRepository.renewProcessingLease(lease, PROCESSING_LEASE)) {
            throw new IllegalStateException("Matching processing lease expired or was fenced by another worker");
        }
    }

    private void advanceDiscoveryCursor(MatchingProcessingLease lease, DriverDiscoveryResult result) {
        if (result.scannedCandidateCount() == 0) return;
        if (!matchingRoundRepository.advanceCandidateScanOffset(lease, result.scanOffset(),
                result.scannedCandidateCount())) {
            throw new IllegalStateException("Matching round cursor could not be advanced under the current lease");
        }
    }
}
