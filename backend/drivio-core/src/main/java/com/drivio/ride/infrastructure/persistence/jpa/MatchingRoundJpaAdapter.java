package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.infrastructure.persistence.jpa.entity.MatchingRoundJpaEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MatchingRoundJpaAdapter implements MatchingRoundRepository {
    private final MatchingRoundJpaRepository repository;
    private final JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    public MatchingRoundJpaAdapter(MatchingRoundJpaRepository repository, JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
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
            if (entity.getStatus() != round.status()) entity.updateFrom(round);
        }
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
    public Optional<MatchingProcessingLease> tryAcquireProcessingLease(
            UUID roundId, UUID ownerId, Duration duration) {
        validateDuration(duration);
        Optional<Long> token = jdbcTemplate.query("""
                UPDATE matching_rounds
                   SET processing_lease_owner = ?,
                       processing_lease_until = clock_timestamp() + (? * INTERVAL '1 millisecond'),
                       processing_lease_fencing_token = processing_lease_fencing_token + 1,
                       version = version + 1
                 WHERE id = ?
                   AND status = 'OPEN'
                   AND (processing_lease_owner IS NULL OR processing_lease_until <= clock_timestamp())
                RETURNING processing_lease_fencing_token
                """, ps -> {
            ps.setObject(1, ownerId);
            ps.setLong(2, duration.toMillis());
            ps.setObject(3, roundId);
        }, rs -> rs.next() ? Optional.of(rs.getLong(1)) : Optional.empty());
        if (token.isEmpty()) return Optional.empty();
        return Optional.of(new MatchingProcessingLease(roundId, ownerId, token.orElseThrow()));
    }

    @Override
    @Transactional
    public boolean renewProcessingLease(MatchingProcessingLease lease, Duration duration) {
        validateDuration(duration);
        int updated = jdbcTemplate.update("""
                UPDATE matching_rounds
                   SET processing_lease_until = clock_timestamp() + (? * INTERVAL '1 millisecond'),
                       version = version + 1
                 WHERE id = ?
                   AND status = 'OPEN'
                   AND processing_lease_owner = ?
                   AND processing_lease_fencing_token = ?
                   AND processing_lease_until > clock_timestamp()
                """, duration.toMillis(), lease.roundId(), lease.ownerId(), lease.fencingToken());
        return updated == 1;
    }

    @Override
    @Transactional
    public boolean assertProcessingLease(MatchingProcessingLease lease) {
        Boolean found = jdbcTemplate.query("""
            SELECT id
              FROM matching_rounds
             WHERE id = ?
               AND status = 'OPEN'
               AND processing_lease_owner = ?
               AND processing_lease_fencing_token = ?
               AND processing_lease_until > clock_timestamp()
             FOR UPDATE
            """,
                ps -> {
                    ps.setObject(1, lease.roundId());
                    ps.setObject(2, lease.ownerId());
                    ps.setLong(3, lease.fencingToken());
                },
                (ResultSetExtractor<Boolean>) ResultSet::next
        );

        return Boolean.TRUE.equals(found);
    }

    @Override
    @Transactional
    public boolean advanceCandidateScanOffset(
            MatchingProcessingLease lease, int expectedOffset, int scannedCount) {
        if (scannedCount < 0) throw new IllegalArgumentException("Scanned candidate count cannot be negative");
        if (scannedCount == 0) return assertProcessingLease(lease);
        if (!assertProcessingLease(lease)) return false;
        int updated = jdbcTemplate.update("""
                UPDATE matching_rounds
                   SET candidate_scan_offset = candidate_scan_offset + ?,
                       version = version + 1
                 WHERE id = ?
                   AND status = 'OPEN'
                   AND candidate_scan_offset = ?
                   AND processing_lease_owner = ?
                   AND processing_lease_fencing_token = ?
                """, scannedCount, lease.roundId(), expectedOffset, lease.ownerId(), lease.fencingToken());
        return updated == 1;
    }

    @Override
    @Transactional
    public boolean releaseProcessingLease(MatchingProcessingLease lease) {
        int updated = jdbcTemplate.update("""
                UPDATE matching_rounds
                   SET processing_lease_owner = NULL,
                       processing_lease_until = NULL,
                       version = version + 1
                 WHERE id = ?
                   AND processing_lease_owner = ?
                   AND processing_lease_fencing_token = ?
                """, lease.roundId(), lease.ownerId(), lease.fencingToken());
        return updated == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchingRound> findRecoverableOpenRoundsCreatedBefore(Instant cutoff, int limit) {
        if (limit < 1) throw new IllegalArgumentException("Limit must be positive");
        return repository.findRecoverableOpenRoundsCreatedBefore(
                        MatchingRoundStatus.OPEN, RideOfferStatus.PENDING, cutoff, PageRequest.of(0, limit))
                .stream().map(MatchingRoundJpaAdapter::toDomain).toList();
    }

    private static void validateDuration(Duration duration) {
        if (duration == null || duration.isZero() || duration.isNegative() || duration.toMillis() < 1) {
            throw new IllegalArgumentException("Lease duration must be at least one millisecond");
        }
    }

    private static void validateUpdate(MatchingRoundJpaEntity current, MatchingRound requested) {
        MatchingStrategy strategy = requested.strategy();
        boolean sameStrategy = current.getCategory() == strategy.category()
                && current.getSearchRadiusKm().compareTo(strategy.searchRadiusKm()) == 0
                && current.getPlatformCommissionPercent().compareTo(strategy.platformCommissionPercent()) == 0
                && current.getReason() == strategy.reason();
        boolean sameIdentity = current.getRideId().equals(requested.rideId())
                && current.getNumber() == requested.number()
                && current.getCreatedAt().equals(requested.createdAt()) && sameStrategy;
        if (!sameIdentity) throw new IllegalStateException("Matching round identity and strategy are immutable");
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
                entity.getStatus(), entity.getCreatedAt(), entity.getCompletedAt(), entity.getCandidateScanOffset());
    }
}
