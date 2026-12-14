package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.domain.event.IntegrationEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Atomically persists the offer, cursor progress and delivery intent under the matching lease. */
@Service
public class CreateRideOfferAttemptService {
    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final RideOfferAttemptRepository offerAttemptRepository;
    private final IntegrationEventPublisher eventPublisher;
    private final Clock clock;

    public CreateRideOfferAttemptService(RideRepository rideRepository, MatchingRoundRepository matchingRoundRepository,
            RideOfferAttemptRepository offerAttemptRepository, IntegrationEventPublisher eventPublisher, Clock clock) {
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.offerAttemptRepository = offerAttemptRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public RideOfferAttempt create(UUID rideId, UUID matchingRoundId, RideRouteSnapshot snapshot,
            MatchingProcessingLease lease, int expectedScanOffset, int scannedCandidateCount) {
        if (!lease.roundId().equals(matchingRoundId) || !matchingRoundRepository.assertProcessingLease(lease)) {
            throw new IllegalStateException("Matching processing lease expired or was fenced by another worker");
        }
        MatchingRound round = matchingRoundRepository.findById(matchingRoundId)
                .orElseThrow(() -> new IllegalArgumentException("Matching round was not found"));
        if (!round.rideId().equals(rideId)) {
            throw new IllegalArgumentException("Matching round does not belong to the requested ride");
        }
        if (round.status() != MatchingRoundStatus.OPEN) {
            throw new IllegalStateException("Cannot create an offer for a closed matching round");
        }
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride was not found"));
        if (ride.status() != RideStatus.MATCHING || ride.driverId() != null) {
            throw new IllegalStateException("Ride is not available for a new driver offer");
        }
        if (!snapshot.pickup().equals(ride.route().origin())
                || !snapshot.destination().equals(ride.route().destination())) {
            throw new IllegalArgumentException("Offer route snapshot does not match the ride route");
        }
        if (snapshot.capturedAt().isBefore(ride.createdAt()) || snapshot.capturedAt().isBefore(round.createdAt())) {
            throw new IllegalArgumentException("Offer snapshot cannot precede the ride or matching round");
        }
        if (offerAttemptRepository.findPendingByRideId(rideId).isPresent()) {
            throw new IllegalStateException("Ride already has a pending driver offer");
        }
        if (offerAttemptRepository.existsByMatchingRoundIdAndDriverId(matchingRoundId, snapshot.driverId())) {
            throw new IllegalStateException("Driver has already received an offer in this matching round");
        }
        Instant createdAt = snapshot.capturedAt();
        if (createdAt.isAfter(clock.instant())) {
            throw new IllegalArgumentException("Offer snapshot cannot be captured in the future");
        }

        RideOfferAttempt attempt = offerAttemptRepository.save(
                RideOfferAttempt.create(matchingRoundId, rideId, snapshot, createdAt));
        if (scannedCandidateCount > 0 && !matchingRoundRepository.advanceCandidateScanOffset(
                lease, expectedScanOffset, scannedCandidateCount)) {
            throw new IllegalStateException("Matching round cursor could not be advanced; offer transaction rolled back");
        }
        eventPublisher.publish(new IntegrationEvent(UUID.randomUUID(), "RideOfferCreated", 1,
                "RideOfferAttempt", attempt.id(), clock.instant(), toPayload(attempt), rideId, null));
        return attempt;
    }

    private static String toPayload(RideOfferAttempt attempt) {
        return "{" + "\"offerAttemptId\":\"" + attempt.id() + "\","
                + "\"rideId\":\"" + attempt.rideId() + "\","
                + "\"matchingRoundId\":\"" + attempt.matchingRoundId().orElseThrow() + "\","
                + "\"driverId\":\"" + attempt.driverId() + "\","
                + "\"createdAt\":\"" + attempt.createdAt() + "\"" + "}";
    }
}
