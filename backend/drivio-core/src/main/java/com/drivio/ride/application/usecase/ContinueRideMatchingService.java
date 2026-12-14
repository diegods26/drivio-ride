package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.dto.PrepareRideOfferResult;
import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import com.drivio.ride.application.port.in.PrepareNextRideOfferUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Performs Redis/OSRM work outside database transactions under a fenced lease. */
@Service
public class ContinueRideMatchingService implements ContinueRideMatchingUseCase {
    private static final Duration PROCESSING_LEASE = Duration.ofMinutes(2);

    private final RideOfferAttemptRepository attemptRepository;
    private final PrepareNextRideOfferUseCase prepareNextOffer;
    private final CompleteMatchingRoundService completeRound;
    private final MatchingRoundRepository roundRepository;

    public ContinueRideMatchingService(
            RideOfferAttemptRepository attemptRepository,
            PrepareNextRideOfferUseCase prepareNextOffer,
            CompleteMatchingRoundService completeRound,
            MatchingRoundRepository roundRepository) {
        this.attemptRepository = attemptRepository;
        this.prepareNextOffer = prepareNextOffer;
        this.completeRound = completeRound;
        this.roundRepository = roundRepository;
    }

    @Override
    public void continueMatching(UUID rideId, UUID matchingRoundId) {
        Optional<MatchingProcessingLease> acquired = roundRepository.tryAcquireProcessingLease(
                matchingRoundId, UUID.randomUUID(), PROCESSING_LEASE);
        if (acquired.isEmpty()) return;

        MatchingProcessingLease lease = acquired.get();
        try {
            boolean open = roundRepository.findById(matchingRoundId)
                    .filter(round -> round.rideId().equals(rideId))
                    .filter(round -> round.status() == MatchingRoundStatus.OPEN)
                    .isPresent();
            if (!open || attemptRepository.findPendingByRideId(rideId).isPresent()) return;

            PrepareRideOfferResult result = prepareNextOffer.prepareNext(rideId, matchingRoundId, lease);
            if (result.offerAttemptId().isPresent()) return;
            completeRound.completeIfExhausted(rideId, matchingRoundId,
                    result.moreNearbyCandidatesAvailable(), lease);
        } finally {
            // A failed/expired lease is deliberately not released by a stale owner.
            roundRepository.releaseProcessingLease(lease);
        }
    }
}
