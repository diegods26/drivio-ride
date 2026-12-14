package com.drivio.ride.domain.model;

import com.drivio.ride.domain.valueobject.MatchingStrategy;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** One bounded attempt to find a driver using a fixed matching strategy. */
public final class MatchingRound {
    private final UUID id;
    private final UUID rideId;
    private final int number;
    private final MatchingStrategy strategy;
    private final MatchingRoundStatus status;
    private final Instant createdAt;
    private final Instant completedAt;
    private final int candidateScanOffset;

    private MatchingRound(UUID id, UUID rideId, int number, MatchingStrategy strategy,
                          MatchingRoundStatus status, Instant createdAt, Instant completedAt,
                          int candidateScanOffset) {
        this.id = Objects.requireNonNull(id, "Matching round id is required");
        this.rideId = Objects.requireNonNull(rideId, "Ride id is required");
        if (number < 1) throw new IllegalArgumentException("Matching round number must be positive");
        this.number = number;
        this.strategy = Objects.requireNonNull(strategy, "Matching strategy is required");
        this.status = Objects.requireNonNull(status, "Matching round status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required");
        this.completedAt = completedAt;
        if (candidateScanOffset < 0) throw new IllegalArgumentException("Candidate scan offset cannot be negative");
        this.candidateScanOffset = candidateScanOffset;
        if (status == MatchingRoundStatus.OPEN && completedAt != null) {
            throw new IllegalArgumentException("Open matching round cannot have a completion time");
        }
        if (status != MatchingRoundStatus.OPEN && completedAt == null) {
            throw new IllegalArgumentException("Completed matching round requires a completion time");
        }
        if (completedAt != null && completedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("Completion cannot precede round creation");
        }
    }

    public static MatchingRound start(UUID rideId, int number, MatchingStrategy strategy, Instant createdAt) {
        return new MatchingRound(UUID.randomUUID(), rideId, number, strategy,
                MatchingRoundStatus.OPEN, createdAt, null, 0);
    }

    public static MatchingRound restore(UUID id, UUID rideId, int number, MatchingStrategy strategy,
                                        MatchingRoundStatus status, Instant createdAt, Instant completedAt) {
        return restore(id, rideId, number, strategy, status, createdAt, completedAt, 0);
    }

    public static MatchingRound restore(UUID id, UUID rideId, int number, MatchingStrategy strategy,
                                        MatchingRoundStatus status, Instant createdAt, Instant completedAt,
                                        int candidateScanOffset) {
        return new MatchingRound(id, rideId, number, strategy, status, createdAt, completedAt,
                candidateScanOffset);
    }

    /** Advances the durable candidate-snapshot cursor after a page has been inspected. */
    public MatchingRound advanceCandidateScanOffset(int scannedCount) {
        if (status != MatchingRoundStatus.OPEN) {
            throw new IllegalStateException("Only an open matching round can advance candidate discovery");
        }
        if (scannedCount < 0) throw new IllegalArgumentException("Scanned candidate count cannot be negative");
        if (scannedCount == 0) return this;
        return new MatchingRound(id, rideId, number, strategy, status, createdAt, completedAt,
                Math.addExact(candidateScanOffset, scannedCount));
    }

    public MatchingRound exhaust(Instant at, int pendingOfferCount) {
        if (pendingOfferCount < 0) throw new IllegalArgumentException("Pending offer count cannot be negative");
        if (pendingOfferCount > 0) {
            throw new IllegalStateException("A matching round cannot be exhausted while offers are pending");
        }
        return complete(MatchingRoundStatus.EXHAUSTED, at);
    }

    public MatchingRound accept(Instant at) {
        return complete(MatchingRoundStatus.ACCEPTED, at);
    }

    public MatchingRound cancel(Instant at) {
        return complete(MatchingRoundStatus.CANCELLED, at);
    }

    private MatchingRound complete(MatchingRoundStatus nextStatus, Instant at) {
        Instant completed = Objects.requireNonNull(at, "Completion time is required");
        if (status != MatchingRoundStatus.OPEN) {
            throw new IllegalStateException("Matching round is no longer open");
        }
        if (completed.isBefore(createdAt)) {
            throw new IllegalArgumentException("Completion cannot precede round creation");
        }
        return new MatchingRound(id, rideId, number, strategy, nextStatus, createdAt, completed, candidateScanOffset);
    }

    public UUID id() { return id; }
    public UUID rideId() { return rideId; }
    public int number() { return number; }
    public MatchingStrategy strategy() { return strategy; }
    public MatchingRoundStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public Instant completedAt() { return completedAt; }
    public int candidateScanOffset() { return candidateScanOffset; }
}
