package com.drivio.ride.application.port.out;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.domain.model.MatchingRound;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Durable repository for the strategy rounds used to match a ride with a driver. */
public interface MatchingRoundRepository {
    MatchingRound save(MatchingRound round);
    Optional<MatchingRound> findById(UUID roundId);
    Optional<MatchingRound> findOpenByRideId(UUID rideId);
    List<MatchingRound> findByRideIdOrderByNumber(UUID rideId);

    /** Atomically advances the cursor while holding and validating the current fencing lease. */
    boolean advanceCandidateScanOffset(MatchingProcessingLease lease, int expectedOffset, int scannedCount);

    /** Uses the PostgreSQL clock and increments a monotonic fencing token on every acquisition. */
    Optional<MatchingProcessingLease> tryAcquireProcessingLease(UUID roundId, UUID ownerId, Duration duration);

    /** Renews only a lease that is still unexpired and has the exact owner/token pair. */
    boolean renewProcessingLease(MatchingProcessingLease lease, Duration duration);

    /** Locks the round row and validates the lease; caller must keep the surrounding transaction open. */
    boolean assertProcessingLease(MatchingProcessingLease lease);

    /** Releases only the exact ownership generation. */
    boolean releaseProcessingLease(MatchingProcessingLease lease);

    List<MatchingRound> findRecoverableOpenRoundsCreatedBefore(Instant cutoff, int limit);
}
