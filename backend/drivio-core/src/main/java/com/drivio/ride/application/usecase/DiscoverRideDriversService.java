package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.DriverDiscoveryResult;
import com.drivio.ride.application.port.in.DiscoverRideDriversUseCase;
import com.drivio.ride.application.port.out.DriverCandidateEligibilityQuery;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.MatchingCandidateSnapshotRepository;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.infrastructure.config.MatchingDiscoveryProperties;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Captures proximity order from Redis once per round, then pages the durable PostgreSQL snapshot and revalidates eligibility. */
@Service
public class DiscoverRideDriversService implements DiscoverRideDriversUseCase {

    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final MatchingCandidateSnapshotRepository candidateSnapshotRepository;
    private final RideOfferAttemptRepository offerAttemptRepository;
    private final RideMatchingStore rideMatchingStore;
    private final DriverCandidateEligibilityQuery eligibilityQuery;
    private final MatchingDiscoveryProperties properties;

    public DiscoverRideDriversService(
            RideRepository rideRepository,
            MatchingRoundRepository matchingRoundRepository,
            MatchingCandidateSnapshotRepository candidateSnapshotRepository,
            RideOfferAttemptRepository offerAttemptRepository,
            RideMatchingStore rideMatchingStore,
            DriverCandidateEligibilityQuery eligibilityQuery,
            MatchingDiscoveryProperties properties
    ) {
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.candidateSnapshotRepository = candidateSnapshotRepository;
        this.offerAttemptRepository = offerAttemptRepository;
        this.rideMatchingStore = rideMatchingStore;
        this.eligibilityQuery = eligibilityQuery;
        this.properties = properties;
    }

    @Override
    public DriverDiscoveryResult discover(UUID rideId, UUID matchingRoundId) {
        MatchingRound round = matchingRoundRepository.findById(matchingRoundId)
                .orElseThrow(() -> new IllegalArgumentException("Matching round was not found"));
        if (!round.rideId().equals(rideId)) {
            throw new IllegalArgumentException("Matching round does not belong to the requested ride");
        }
        if (round.status() != MatchingRoundStatus.OPEN) {
            throw new IllegalStateException("Drivers can only be discovered for an open matching round");
        }

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride was not found"));
        if (ride.status() != RideStatus.MATCHING) {
            throw new IllegalStateException("Drivers can only be discovered for a ride being matched");
        }

        if (!candidateSnapshotRepository.exists(round.id())) {
            List<UUID> nearbyDriverIds = rideMatchingStore.findNearbyDriverIdsWithinRadius(
                    ride.route().origin().latitude(),
                    ride.route().origin().longitude(),
                    round.strategy().searchRadiusKm().doubleValue()
            );
            candidateSnapshotRepository.createIfAbsent(round.id(), nearbyDriverIds);
        }

        List<UUID> snapshotPage = candidateSnapshotRepository.findPage(
                round.id(), round.candidateScanOffset(), Math.addExact(properties.getScanLimit(), 1));
        if (snapshotPage == null || snapshotPage.isEmpty()) {
            return new DriverDiscoveryResult(List.of(), 0, false, round.candidateScanOffset());
        }

        List<UUID> distinctNearbyDriverIds = snapshotPage.stream().distinct().toList();
        boolean moreNearbyCandidatesAvailable = distinctNearbyDriverIds.size() > properties.getScanLimit();
        List<UUID> scannedDriverIds = distinctNearbyDriverIds.stream()
                .limit(properties.getScanLimit()).toList();

        Set<UUID> alreadyOfferedDriverIds = offerAttemptRepository
                .findByMatchingRoundIdOrderByCreatedAt(round.id()).stream()
                .map(attempt -> attempt.driverId())
                .collect(Collectors.toSet());

        List<UUID> candidatesToValidate = scannedDriverIds.stream()
                .filter(driverId -> !alreadyOfferedDriverIds.contains(driverId))
                .toList();
        if (candidatesToValidate.isEmpty()) {
            return new DriverDiscoveryResult(List.of(), scannedDriverIds.size(), moreNearbyCandidatesAvailable,
                    round.candidateScanOffset());
        }

        Set<UUID> eligibleDriverIds = eligibilityQuery.findEligibleDriverIds(
                candidatesToValidate, round.strategy().category());
        if (eligibleDriverIds == null || eligibleDriverIds.isEmpty()) {
            return new DriverDiscoveryResult(List.of(), scannedDriverIds.size(), moreNearbyCandidatesAvailable,
                    round.candidateScanOffset());
        }

        List<UUID> orderedEligibleDriverIds = candidatesToValidate.stream()
                .filter(eligibleDriverIds::contains)
                .toList();
        return new DriverDiscoveryResult(orderedEligibleDriverIds, scannedDriverIds.size(),
                moreNearbyCandidatesAvailable, round.candidateScanOffset());
    }
}
