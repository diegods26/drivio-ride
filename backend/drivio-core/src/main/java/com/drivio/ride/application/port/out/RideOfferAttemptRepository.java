package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.model.RideOfferAttempt;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Durable store for individual driver offer attempts; Redis remains an ephemeral delivery index. */
public interface RideOfferAttemptRepository {

    RideOfferAttempt save(RideOfferAttempt attempt);

    Optional<RideOfferAttempt> findById(UUID attemptId);

    Optional<RideOfferAttempt> findPendingByRideId(UUID rideId);

    List<RideOfferAttempt> findByRideIdOrderByCreatedAt(UUID rideId);

    List<RideOfferAttempt> findByMatchingRoundIdOrderByCreatedAt(UUID matchingRoundId);

    boolean existsByMatchingRoundIdAndDriverId(UUID matchingRoundId, UUID driverId);

    /** Atomically claims one undelivered pending attempt for a dispatch attempt. */
    Optional<RideOfferAttempt> claimPendingUndeliveredForDispatch(
            UUID attemptId, Instant now, Instant retryBefore);

    /** Atomically claims a bounded batch for recovery after missed Kafka/WebSocket delivery. */
    List<RideOfferAttempt> claimNextPendingUndeliveredForDispatch(
            Instant now, Instant retryBefore, int limit);

    /** Atomically starts the offer TTL once, for the assigned driver only. */
    boolean markDeliveredIfPendingAndUndelivered(
            UUID attemptId, UUID driverId, Instant deliveredAt, Instant expiresAt);

    /** Atomically accepts the offer and assigns the ride, only while both are still available. */
    boolean acceptAndAssignRide(UUID attemptId, UUID driverId, Instant respondedAt);

    /** Atomically records a driver decline before the authoritative deadline. */
    boolean declineIfPendingAndUnexpired(UUID attemptId, UUID driverId, Instant respondedAt);

    /**
     * Atomically expires a delivered offer only while the caller
     * still owns a valid expiration claim.
     */
    boolean expireIfDue(UUID attemptId, UUID claimToken);

    /** Returns a bounded page of delivered offers whose response deadline has elapsed. */
    List<UUID> findDuePendingAttemptIds(Instant now, int limit);

    /**
     * Schedules a retry for an overdue offer whose expiration processing failed.
     * The update only applies while the attempt remains pending and its claim is valid.
     */
    boolean scheduleExpirationRetry(
            UUID attemptId,
            Duration backoff,
            UUID claimToken
    );

    /**
     * Atomically claims a bounded batch of overdue delivered offers.
     * PostgreSQL determines the claim and lease timestamps.
     */
    List<UUID> claimDuePendingAttemptIds(
            Duration leaseDuration,
            UUID claimToken,
            int limit
    );

}
