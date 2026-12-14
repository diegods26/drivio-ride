package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.infrastructure.persistence.jpa.entity.MatchingRoundJpaEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.PageRequest;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MatchingRoundJpaAdapter implements MatchingRoundRepository {

    private final MatchingRoundJpaRepository repository;

    @PersistenceContext
    private EntityManager entityManager;

    public MatchingRoundJpaAdapter(MatchingRoundJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public MatchingRound save(MatchingRound round) {
        MatchingRoundJpaEntity entity = repository.findById(round.id()).orElse(null);
        if (entity == null) {
            entity = new MatchingRoundJpaEntity(round);
            entityManager.persist(entity);
        } else {
            validateUpdate(entity, round);
            if (entity.getStatus() != round.status()) {
                entity.updateFrom(round);
            }
        }
        // Flush the state transition before a subsequent OPEN round is inserted.
        // PostgreSQL's partial unique index is immediate, so insert-before-update
        // flush ordering must not temporarily create two OPEN rounds for one ride.
        entityManager.flush();
        return toDomain(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MatchingRound> findById(UUID roundId) {
        return repository.findById(roundId).map(MatchingRoundJpaAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MatchingRound> findOpenByRideId(UUID rideId) {
        return repository.findFirstByRideIdAndStatus(rideId, MatchingRoundStatus.OPEN)
                .map(MatchingRoundJpaAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchingRound> findByRideIdOrderByNumber(UUID rideId) {
        return repository.findByRideIdOrderByNumberAsc(rideId).stream()
                .map(MatchingRoundJpaAdapter::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean advanceCandidateScanOffset(UUID roundId, int expectedOffset, int scannedCount) {
        if (scannedCount < 0) throw new IllegalArgumentException("Scanned candidate count cannot be negative");
        if (scannedCount == 0) return true;
        return repository.advanceCandidateScanOffset(roundId, expectedOffset, scannedCount,
                MatchingRoundStatus.OPEN) == 1;
    }

    @Override
    @Transactional
    public boolean tryAcquireProcessingLease(UUID roundId, UUID ownerId, Instant now, Instant leaseUntil) {
        if (leaseUntil.isBefore(now) || leaseUntil.equals(now)) {
            throw new IllegalArgumentException("Lease expiration must be after acquisition time");
        }
        return repository.tryAcquireProcessingLease(roundId, ownerId, now, leaseUntil,
                MatchingRoundStatus.OPEN) == 1;
    }

    @Override
    @Transactional
    public boolean releaseProcessingLease(UUID roundId, UUID ownerId) {
        return repository.releaseProcessingLease(roundId, ownerId) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchingRound> findRecoverableOpenRoundsCreatedBefore(Instant cutoff, int limit) {
        if (limit < 1) throw new IllegalArgumentException("Limit must be positive");
        return repository.findRecoverableOpenRoundsCreatedBefore(
                        MatchingRoundStatus.OPEN, RideOfferStatus.PENDING,
                        cutoff, PageRequest.of(0, limit))
                .stream().map(MatchingRoundJpaAdapter::toDomain).toList();
    }

    private static void validateUpdate(MatchingRoundJpaEntity current, MatchingRound requested) {
        MatchingStrategy requestedStrategy = requested.strategy();
        boolean sameStrategy = current.getCategory() == requestedStrategy.category()
                && current.getSearchRadiusKm().compareTo(requestedStrategy.searchRadiusKm()) == 0
                && current.getPlatformCommissionPercent()
                        .compareTo(requestedStrategy.platformCommissionPercent()) == 0
                && current.getReason() == requestedStrategy.reason();
        boolean sameIdentity = current.getRideId().equals(requested.rideId())
                && current.getNumber() == requested.number()
                && current.getCreatedAt().equals(requested.createdAt())
                && sameStrategy;
        if (!sameIdentity) {
            throw new IllegalStateException("Matching round identity and strategy are immutable");
        }
        if (current.getCandidateScanOffset() != requested.candidateScanOffset()) {
            throw new IllegalStateException("Candidate snapshot offset must be advanced through its atomic repository operation");
        }
        if (current.getStatus() != MatchingRoundStatus.OPEN
                && (current.getStatus() != requested.status()
                || !Objects.equals(current.getCompletedAt(), requested.completedAt()))) {
            throw new IllegalStateException("A completed matching round cannot be changed or reopened");
        }
    }

    private static MatchingRound toDomain(MatchingRoundJpaEntity entity) {
        MatchingStrategy strategy = new MatchingStrategy(entity.getCategory(), entity.getSearchRadiusKm(),
                entity.getPlatformCommissionPercent(), entity.getReason());
        return MatchingRound.restore(entity.getId(), entity.getRideId(), entity.getNumber(), strategy,
                entity.getStatus(), entity.getCreatedAt(), entity.getCompletedAt(),
                entity.getCandidateScanOffset());
    }
}
