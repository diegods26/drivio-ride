package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.infrastructure.persistence.jpa.entity.MatchingRoundJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchingRoundJpaRepository extends JpaRepository<MatchingRoundJpaEntity, UUID> {

    Optional<MatchingRoundJpaEntity> findFirstByRideIdAndStatus(UUID rideId, MatchingRoundStatus status);

    List<MatchingRoundJpaEntity> findByRideIdOrderByNumberAsc(UUID rideId);

    @Query("select r from MatchingRoundJpaEntity r where r.status = :openStatus "
            + "and r.createdAt < :cutoff and not exists ("
            + "select a.id from RideOfferAttemptJpaEntity a where a.matchingRoundId = r.id "
            + "and a.status = :pendingStatus) order by r.createdAt asc")
    List<MatchingRoundJpaEntity> findRecoverableOpenRoundsCreatedBefore(
            @Param("openStatus") MatchingRoundStatus openStatus,
            @Param("pendingStatus") RideOfferStatus pendingStatus,
            @Param("cutoff") Instant cutoff, Pageable pageable);

    @Modifying
    @Transactional
    @Query("update MatchingRoundJpaEntity r set r.processingLeaseOwner = :ownerId, "
            + "r.processingLeaseUntil = :leaseUntil, r.version = r.version + 1 "
            + "where r.id = :roundId and r.status = :openStatus "
            + "and (r.processingLeaseOwner is null or r.processingLeaseUntil <= :now or r.processingLeaseOwner = :ownerId)")
    int tryAcquireProcessingLease(@Param("roundId") UUID roundId,
                                  @Param("ownerId") UUID ownerId,
                                  @Param("now") Instant now,
                                  @Param("leaseUntil") Instant leaseUntil,
                                  @Param("openStatus") MatchingRoundStatus openStatus);

    @Modifying
    @Transactional
    @Query("update MatchingRoundJpaEntity r set r.processingLeaseOwner = null, "
            + "r.processingLeaseUntil = null, r.version = r.version + 1 "
            + "where r.id = :roundId and r.processingLeaseOwner = :ownerId")
    int releaseProcessingLease(@Param("roundId") UUID roundId, @Param("ownerId") UUID ownerId);

    @Modifying
    @Transactional
    @Query("update MatchingRoundJpaEntity r set r.candidateScanOffset = r.candidateScanOffset + :scannedCount, "
            + "r.version = r.version + 1 where r.id = :roundId and r.status = :openStatus "
            + "and r.candidateScanOffset = :expectedOffset")
    int advanceCandidateScanOffset(@Param("roundId") UUID roundId,
                                   @Param("expectedOffset") int expectedOffset,
                                   @Param("scannedCount") int scannedCount,
                                   @Param("openStatus") MatchingRoundStatus openStatus);
}
