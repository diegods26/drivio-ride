package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import com.drivio.ride.infrastructure.persistence.jpa.entity.RideOfferAttemptJpaEntity;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RideOfferAttemptJpaAdapter implements RideOfferAttemptRepository {
    private final RideOfferAttemptJpaRepository repository;
    @PersistenceContext
    private EntityManager entityManager;

    public RideOfferAttemptJpaAdapter(RideOfferAttemptJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public RideOfferAttempt save(RideOfferAttempt attempt) {
        return toDomain(repository.save(toEntity(attempt)));
    }

    @Override
    public Optional<RideOfferAttempt> findById(UUID attemptId) {
        return repository.findById(attemptId).map(RideOfferAttemptJpaAdapter::toDomain);
    }

    @Override
    public Optional<RideOfferAttempt> findPendingByRideId(UUID rideId) {
        return repository.findFirstByRideIdAndStatus(rideId, RideOfferStatus.PENDING)
                .map(RideOfferAttemptJpaAdapter::toDomain);
    }

    @Override
    public List<RideOfferAttempt> findByRideIdOrderByCreatedAt(UUID rideId) {
        return repository.findByRideIdOrderByCreatedAtAsc(rideId).stream()
                .map(RideOfferAttemptJpaAdapter::toDomain).toList();
    }

    @Override
    public List<RideOfferAttempt> findByMatchingRoundIdOrderByCreatedAt(UUID matchingRoundId) {
        return repository.findByMatchingRoundIdOrderByCreatedAtAsc(matchingRoundId).stream()
                .map(RideOfferAttemptJpaAdapter::toDomain).toList();
    }

    @Override
    public boolean existsByMatchingRoundIdAndDriverId(UUID matchingRoundId, UUID driverId) {
        return repository.existsByMatchingRoundIdAndDriverId(matchingRoundId, driverId);
    }

    @Override
    @Transactional
    public Optional<RideOfferAttempt> claimPendingUndeliveredForDispatch(
            UUID attemptId, Instant now, Instant retryBefore) {
        @SuppressWarnings("unchecked")
        List<Object> claimedIds = entityManager.createNativeQuery("""
                UPDATE ride_offer_attempts
                   SET last_dispatch_attempt_at = :now,
                       dispatch_attempt_count = dispatch_attempt_count + 1
                 WHERE id = :attemptId
                   AND status = 'PENDING'
                   AND delivered_at IS NULL
                   AND (last_dispatch_attempt_at IS NULL OR last_dispatch_attempt_at <= :retryBefore)
                RETURNING id
                """)
                .setParameter("now", now)
                .setParameter("attemptId", attemptId)
                .setParameter("retryBefore", retryBefore)
                .getResultList();
        if (claimedIds.isEmpty()) return Optional.empty();
        entityManager.clear();
        return repository.findById((UUID) claimedIds.get(0)).map(RideOfferAttemptJpaAdapter::toDomain);
    }

    @Override
    @Transactional
    public List<RideOfferAttempt> claimNextPendingUndeliveredForDispatch(
            Instant now, Instant retryBefore, int limit) {
        if (limit < 1) throw new IllegalArgumentException("Dispatch claim limit must be positive");
        @SuppressWarnings("unchecked")
        List<Object> claimedIds = entityManager.createNativeQuery("""
                WITH candidates AS (
                    SELECT id
                    FROM ride_offer_attempts
                    WHERE status = 'PENDING'
                      AND delivered_at IS NULL
                      AND (last_dispatch_attempt_at IS NULL OR last_dispatch_attempt_at <= :retryBefore)
                    ORDER BY created_at ASC
                    LIMIT :batchLimit
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE ride_offer_attempts AS attempt
                   SET last_dispatch_attempt_at = :now,
                       dispatch_attempt_count = dispatch_attempt_count + 1
                  FROM candidates
                 WHERE attempt.id = candidates.id
                RETURNING attempt.id
                """)
                .setParameter("now", now)
                .setParameter("retryBefore", retryBefore)
                .setParameter("batchLimit", limit)
                .getResultList();
        if (claimedIds.isEmpty()) return List.of();
        List<UUID> ids = claimedIds.stream().map(value -> (UUID) value).toList();
        entityManager.clear();
        return repository.findAllById(ids).stream().map(RideOfferAttemptJpaAdapter::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean markDeliveredIfPendingAndUndelivered(
            UUID attemptId, UUID driverId, Instant deliveredAt, Instant expiresAt) {
        return repository.markDeliveredIfPendingAndUndelivered(
                attemptId, driverId, deliveredAt, expiresAt) == 1;
    }


    @Override
    @Transactional
    public boolean acceptAndAssignRide(UUID attemptId, UUID driverId, Instant respondedAt) {
        @SuppressWarnings("unchecked")
        List<Object> acceptedIds = entityManager.createNativeQuery("""
                WITH valid_attempt AS MATERIALIZED (
                    SELECT id, ride_id
                      FROM ride_offer_attempts
                     WHERE id = :attemptId
                       AND driver_id = :driverId
                       AND status = 'PENDING'
                       AND delivered_at IS NOT NULL
                       AND expires_at > :respondedAt
                     FOR UPDATE
                ), accepted_ride AS (
                    UPDATE rides AS ride
                       SET driver_id = :driverId,
                           status = 'ACCEPTED',
                           updated_at = :respondedAt,
                           version = ride.version + 1
                      FROM valid_attempt
                     WHERE ride.id = valid_attempt.ride_id
                       AND ride.status = 'MATCHING'
                       AND ride.driver_id IS NULL
                    RETURNING ride.id
                ), accepted_attempt AS (
                    UPDATE ride_offer_attempts AS attempt
                       SET status = 'ACCEPTED',
                           responded_at = :respondedAt
                      FROM valid_attempt, accepted_ride
                     WHERE attempt.id = valid_attempt.id
                       AND attempt.ride_id = accepted_ride.id
                    RETURNING attempt.id
                )
                SELECT id FROM accepted_attempt
                """)
                .setParameter("attemptId", attemptId)
                .setParameter("driverId", driverId)
                .setParameter("respondedAt", respondedAt)
                .getResultList();
        entityManager.clear();
        return !acceptedIds.isEmpty();
    }

    @Override
    @Transactional
    public boolean declineIfPendingAndUnexpired(UUID attemptId, UUID driverId, Instant respondedAt) {
        int updated = entityManager.createNativeQuery("""
                UPDATE ride_offer_attempts
                   SET status = 'DECLINED', responded_at = :respondedAt
                 WHERE id = :attemptId
                   AND driver_id = :driverId
                   AND status = 'PENDING'
                   AND delivered_at IS NOT NULL
                   AND expires_at > :respondedAt
                """)
                .setParameter("attemptId", attemptId)
                .setParameter("driverId", driverId)
                .setParameter("respondedAt", respondedAt)
                .executeUpdate();
        entityManager.clear();
        return updated == 1;
    }

    @Override
    @Transactional
    public boolean expireIfDue(UUID attemptId, UUID claimToken) {

        if (attemptId == null) {
            throw new IllegalArgumentException(
                    "Offer attempt ID must not be null"
            );
        }

        if (claimToken == null) {
            throw new IllegalArgumentException(
                    "Expiration claim token must not be null"
            );
        }

        int updated = entityManager.createNativeQuery("""
        UPDATE ride_offer_attempts
           SET status = 'EXPIRED',
               responded_at = statement_timestamp(),
               expiration_retry_at = NULL,
               expiration_claimed_until = NULL,
               expiration_claim_token = NULL
         WHERE id = :attemptId
           AND status = 'PENDING'
           AND delivered_at IS NOT NULL
           AND expires_at <= statement_timestamp()
           AND expiration_claim_token = :claimToken
           AND expiration_claimed_until > statement_timestamp()
        """)
                .setParameter("attemptId", attemptId)
                .setParameter("claimToken", claimToken)
                .executeUpdate();

        entityManager.clear();

        return updated == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findDuePendingAttemptIds(Instant now, int limit) {
        if (limit < 1) throw new IllegalArgumentException("Expiration batch limit must be positive");
        return repository.findDuePendingAttemptIds(now, limit);
    }

    @Override
    @Transactional
    public boolean scheduleExpirationRetry(
            UUID attemptId,
            Duration backoff,
            UUID claimToken
    ) {
        if (attemptId == null) {
            throw new IllegalArgumentException(
                    "Offer attempt ID must not be null"
            );
        }

        if (backoff == null || backoff.isZero() || backoff.isNegative()) {
            throw new IllegalArgumentException(
                    "Expiration retry backoff must be positive"
            );
        }

        if (claimToken == null) {
            throw new IllegalArgumentException(
                    "Expiration claim token must not be null"
            );
        }

        return repository.scheduleExpirationRetry(
                attemptId,
                backoff.toMillis(),
                claimToken
        ) == 1;
    }

    @Override
    @Transactional
    public List<UUID> claimDuePendingAttemptIds(
            Duration leaseDuration,
            UUID claimToken,
            int limit
    ) {
        if (leaseDuration == null
                || leaseDuration.isZero()
                || leaseDuration.isNegative()) {
            throw new IllegalArgumentException(
                    "Expiration claim lease must be positive"
            );
        }

        if (claimToken == null) {
            throw new IllegalArgumentException(
                    "Expiration claim token must not be null"
            );
        }

        if (limit < 1) {
            throw new IllegalArgumentException(
                    "Expiration claim limit must be positive"
            );
        }

        return repository.claimDuePendingAttemptIds(
                claimToken,
                leaseDuration.toMillis(),
                limit
        );
    }

    private static RideOfferAttemptJpaEntity toEntity(RideOfferAttempt attempt) {
        RideRouteSnapshot snapshot = attempt.routeSnapshot();
        return new RideOfferAttemptJpaEntity(
                attempt.id(), attempt.matchingRoundId().orElse(null), attempt.rideId(),
                attempt.driverId(), attempt.status(),
                snapshot.driverLocationAtOffer().latitude(), snapshot.driverLocationAtOffer().longitude(),
                snapshot.pickup().latitude(), snapshot.pickup().longitude(),
                snapshot.destination().latitude(), snapshot.destination().longitude(),
                snapshot.driverToPickup().distanceMeters(), snapshot.driverToPickup().durationSeconds(),
                snapshot.driverToPickup().encodedGeometry(),
                snapshot.pickupToDestination().distanceMeters(), snapshot.pickupToDestination().durationSeconds(),
                snapshot.pickupToDestination().encodedGeometry(),
                attempt.createdAt(), attempt.deliveredAt(), attempt.expiresAt(), attempt.respondedAt()
        );
    }

    private static RideOfferAttempt toDomain(RideOfferAttemptJpaEntity entity) {
        RideRouteSnapshot snapshot = new RideRouteSnapshot(
                entity.getDriverId(),
                new Coordinate(entity.getDriverLatitude(), entity.getDriverLongitude()),
                new Coordinate(entity.getPickupLatitude(), entity.getPickupLongitude()),
                new Coordinate(entity.getDestinationLatitude(), entity.getDestinationLongitude()),
                new RouteEstimate(entity.getApproachDistanceMeters(), entity.getApproachDurationSeconds(), entity.getApproachGeometry()),
                new RouteEstimate(entity.getTripDistanceMeters(), entity.getTripDurationSeconds(), entity.getTripGeometry()),
                entity.getCreatedAt()
        );
        return RideOfferAttempt.restore(entity.getId(), entity.getMatchingRoundId(), entity.getRideId(),
                snapshot, entity.getStatus(),
                entity.getCreatedAt(), entity.getDeliveredAt(), entity.getExpiresAt(), entity.getRespondedAt());
    }
}
