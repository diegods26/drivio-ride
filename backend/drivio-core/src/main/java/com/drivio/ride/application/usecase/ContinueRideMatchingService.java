package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.PrepareRideOfferResult;
import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import com.drivio.ride.application.port.in.PrepareNextRideOfferUseCase;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.time.Clock;
import java.time.Duration;

/** Performs discovery and routing outside a database transaction, then delegates finalization. */
@Service
public class ContinueRideMatchingService implements ContinueRideMatchingUseCase {

    private final RideOfferAttemptRepository attemptRepository;
    private final PrepareNextRideOfferUseCase prepareNextOffer;
    private final CompleteMatchingRoundService completeRound;
    private final MatchingRoundRepository roundRepository;
    private final Clock clock;
    private static final Duration PROCESSING_LEASE = Duration.ofMinutes(2);

    public ContinueRideMatchingService(
            RideOfferAttemptRepository attemptRepository,
            PrepareNextRideOfferUseCase prepareNextOffer,
            CompleteMatchingRoundService completeRound,
            MatchingRoundRepository roundRepository,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.prepareNextOffer = prepareNextOffer;
        this.completeRound = completeRound;
        this.roundRepository = roundRepository;
        this.clock = clock;
    }

    @Override
    public void continueMatching(UUID rideId, UUID matchingRoundId) {
        UUID leaseOwner = UUID.randomUUID();
        var now = clock.instant();
        if (!roundRepository.tryAcquireProcessingLease(matchingRoundId, leaseOwner,
                now, now.plus(PROCESSING_LEASE))) return;
        try {
            boolean open = roundRepository.findById(matchingRoundId)
                    .filter(round -> round.rideId().equals(rideId))
                    .filter(round -> round.status() == MatchingRoundStatus.OPEN)
                    .isPresent();
            if (!open || attemptRepository.findPendingByRideId(rideId).isPresent()) return;
            PrepareRideOfferResult result = prepareNextOffer.prepareNext(rideId, matchingRoundId);
            if (result.offerAttemptId().isPresent()) return;
            completeRound.completeIfExhausted(rideId, matchingRoundId, result.moreNearbyCandidatesAvailable());
        } finally {
            roundRepository.releaseProcessingLease(matchingRoundId, leaseOwner);
        }
    }
}
