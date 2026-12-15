package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.infrastructure.persistence.jpa.entity.RideOfferAttemptJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideOfferAttemptJpaRepository extends JpaRepository<RideOfferAttemptJpaEntity, UUID> {
    Optional<RideOfferAttemptJpaEntity> findFirstByRideIdAndStatus(UUID rideId, RideOfferStatus status);
    List<RideOfferAttemptJpaEntity> findByRideIdOrderByCreatedAtAsc(UUID rideId);
    List<RideOfferAttemptJpaEntity> findByMatchingRoundIdOrderByCreatedAtAsc(UUID matchingRoundId);
    boolean existsByMatchingRoundIdAndDriverId(UUID matchingRoundId, UUID driverId);


    @Query(value = """
        SELECT id
          FROM ride_offer_attempts
         WHERE status = 'PENDING'
           AND delivered_at IS NOT NULL
           AND (
                (expiration_retry_at IS NULL AND expires_at <= :now)
                OR expiration_retry_at <= :now
           )
         ORDER BY COALESCE(expiration_retry_at, expires_at) ASC, id ASC
         LIMIT :batchLimit
        """, nativeQuery = true)
    List<UUID> findDuePendingAttemptIds(
            @Param("now") java.time.Instant now,
            @Param("batchLimit") int batchLimit);


    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE ride_offer_attempts
               SET delivered_at = :deliveredAt,
                   expires_at = :expiresAt
             WHERE id = :attemptId
               AND driver_id = :driverId
               AND status = 'PENDING'
               AND delivered_at IS NULL
            """, nativeQuery = true)
    int markDeliveredIfPendingAndUndelivered(
            @Param("attemptId") UUID attemptId,
            @Param("driverId") UUID driverId,
            @Param("deliveredAt") java.time.Instant deliveredAt,
            @Param("expiresAt") java.time.Instant expiresAt);

    @Query(value = """
    WITH candidates AS MATERIALIZED (
        SELECT id
          FROM ride_offer_attempts
         WHERE status = 'PENDING'
           AND delivered_at IS NOT NULL
           AND expires_at <= statement_timestamp()
           AND (
                expiration_retry_at IS NULL
                OR expiration_retry_at <= statement_timestamp()
           )
           AND (
                expiration_claimed_until IS NULL
                OR expiration_claimed_until <= statement_timestamp()
           )
         ORDER BY COALESCE(expiration_retry_at, expires_at) ASC, id ASC
         LIMIT :batchLimit
         FOR UPDATE SKIP LOCKED
    )
    UPDATE ride_offer_attempts AS attempt
       SET expiration_claimed_until =
               statement_timestamp()
               + CAST(:leaseMillis AS BIGINT) * INTERVAL '1 millisecond',
           expiration_claim_token = :claimToken
      FROM candidates
     WHERE attempt.id = candidates.id
    RETURNING attempt.id
    """, nativeQuery = true)
    List<UUID> claimDuePendingAttemptIds(
            @Param("claimToken") UUID claimToken,
            @Param("leaseMillis") long leaseMillis,
            @Param("batchLimit") int batchLimit
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
    UPDATE ride_offer_attempts
       SET expiration_retry_at =
               statement_timestamp()
               + CAST(:backoffMillis AS BIGINT) * INTERVAL '1 millisecond',
           expiration_claimed_until = NULL,
           expiration_claim_token = NULL
     WHERE id = :attemptId
       AND status = 'PENDING'
       AND delivered_at IS NOT NULL
       AND expires_at <= statement_timestamp()
       AND expiration_claimed_until > statement_timestamp()
       AND expiration_claim_token = :claimToken
    """, nativeQuery = true)
    int scheduleExpirationRetry(
            @Param("attemptId") UUID attemptId,
            @Param("backoffMillis") long backoffMillis,
            @Param("claimToken") UUID claimToken
    );

}
