package com.drivio.ride.infrastructure.persistence.jpa.entity;

import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.MatchingStrategyReason;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "matching_rounds")
public class MatchingRoundJpaEntity {
    @Id @Column(name = "id", nullable = false)
    private UUID id;
    @Column(name = "ride_id", nullable = false)
    private UUID rideId;
    @Column(name = "round_number", nullable = false)
    private int number;
    @Enumerated(EnumType.STRING) @Column(name = "category", nullable = false, length = 20)
    private RideCategory category;
    @Column(name = "search_radius_km", nullable = false, precision = 4, scale = 1)
    private BigDecimal searchRadiusKm;
    @Column(name = "platform_commission_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal platformCommissionPercent;
    @Enumerated(EnumType.STRING) @Column(name = "reason", nullable = false, length = 40)
    private MatchingStrategyReason reason;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 20)
    private MatchingRoundStatus status;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "candidate_scan_offset", nullable = false)
    private int candidateScanOffset;
    @Column(name = "processing_lease_owner")
    private UUID processingLeaseOwner;
    @Column(name = "processing_lease_until")
    private Instant processingLeaseUntil;
    @Column(name = "processing_lease_fencing_token", nullable = false)
    private long processingLeaseFencingToken;
    @Version @Column(name = "version", nullable = false)
    private long version;

    protected MatchingRoundJpaEntity() { }

    public MatchingRoundJpaEntity(MatchingRound round) { updateFrom(round); }

    public void updateFrom(MatchingRound round) {
        MatchingStrategy strategy = round.strategy();
        this.id = round.id();
        this.rideId = round.rideId();
        this.number = round.number();
        this.category = strategy.category();
        this.searchRadiusKm = strategy.searchRadiusKm();
        this.platformCommissionPercent = strategy.platformCommissionPercent();
        this.reason = strategy.reason();
        this.status = round.status();
        this.createdAt = round.createdAt();
        this.completedAt = round.completedAt();
        this.candidateScanOffset = round.candidateScanOffset();
        if (round.status() != MatchingRoundStatus.OPEN) {
            this.processingLeaseOwner = null;
            this.processingLeaseUntil = null;
        }
    }

    public UUID getId() { return id; }
    public UUID getRideId() { return rideId; }
    public int getNumber() { return number; }
    public RideCategory getCategory() { return category; }
    public BigDecimal getSearchRadiusKm() { return searchRadiusKm; }
    public BigDecimal getPlatformCommissionPercent() { return platformCommissionPercent; }
    public MatchingStrategyReason getReason() { return reason; }
    public MatchingRoundStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public int getCandidateScanOffset() { return candidateScanOffset; }
    public UUID getProcessingLeaseOwner() { return processingLeaseOwner; }
    public Instant getProcessingLeaseUntil() { return processingLeaseUntil; }
    public long getProcessingLeaseFencingToken() { return processingLeaseFencingToken; }
}
