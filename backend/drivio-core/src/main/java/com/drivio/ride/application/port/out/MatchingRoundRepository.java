package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.model.MatchingRound;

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

    /** Atomically advances a round cursor only when the expected offset is still current. */
    boolean advanceCandidateScanOffset(UUID roundId, int expectedOffset, int scannedCount);

    /** Acquires an expiring distributed processing lease for an OPEN round. */
    boolean tryAcquireProcessingLease(UUID roundId, UUID ownerId, Instant now, Instant leaseUntil);

    /** Releases a lease only when the caller still owns it. */
    boolean releaseProcessingLease(UUID roundId, UUID ownerId);

    List<MatchingRound> findRecoverableOpenRoundsCreatedBefore(Instant cutoff, int limit);
}
