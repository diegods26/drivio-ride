package com.drivio.ride.domain.model;

import com.drivio.ride.domain.valueobject.RideRouteSnapshot;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Durable, driver-specific offer attempt. Its response window starts only after delivery is acknowledged. */
public final class RideOfferAttempt {

    public static final Duration OFFER_TTL = Duration.ofSeconds(10);

    private final UUID id;
    private final UUID matchingRoundId;
    private final UUID rideId;
    private final RideRouteSnapshot routeSnapshot;
    private final RideOfferStatus status;
    private final Instant createdAt;
    private final Instant deliveredAt;
    private final Instant expiresAt;
    private final Instant respondedAt;

    private RideOfferAttempt(UUID id, UUID matchingRoundId, UUID rideId, RideRouteSnapshot routeSnapshot,
                             RideOfferStatus status, Instant createdAt, Instant deliveredAt,
                             Instant expiresAt, Instant respondedAt) {
        this.id = Objects.requireNonNull(id, "Offer attempt id is required");
        this.matchingRoundId = matchingRoundId;
        this.rideId = Objects.requireNonNull(rideId, "Ride id is required");
        this.routeSnapshot = Objects.requireNonNull(routeSnapshot, "Route snapshot is required");
        this.status = Objects.requireNonNull(status, "Offer status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required");
        this.deliveredAt = deliveredAt;
        this.expiresAt = expiresAt;
        this.respondedAt = respondedAt;

        if (!routeSnapshot.capturedAt().equals(createdAt)) {
            throw new IllegalArgumentException("Route snapshot must be captured at offer creation");
        }
        if ((deliveredAt == null) != (expiresAt == null)) {
            throw new IllegalArgumentException("Delivery and expiration timestamps must both be present or absent");
        }
        if (deliveredAt != null && (deliveredAt.isBefore(createdAt)
                || !expiresAt.equals(deliveredAt.plus(OFFER_TTL)))) {
            throw new IllegalArgumentException("Offer must expire exactly 10 seconds after delivery");
        }
        if (status == RideOfferStatus.PENDING && respondedAt != null) {
            throw new IllegalArgumentException("Pending offer cannot have a response time");
        }
        if (status != RideOfferStatus.PENDING && respondedAt == null) {
            throw new IllegalArgumentException("Completed offer must have a response time");
        }
        if (respondedAt != null && respondedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("Response cannot precede offer creation");
        }
        if ((status == RideOfferStatus.ACCEPTED || status == RideOfferStatus.DECLINED
                || status == RideOfferStatus.EXPIRED) && deliveredAt == null) {
            throw new IllegalArgumentException("A response requires a delivered offer");
        }
        if (status == RideOfferStatus.ACCEPTED && !respondedAt.isBefore(expiresAt)) {
            throw new IllegalArgumentException("Offer cannot be accepted at or after expiration");
        }
        if (status == RideOfferStatus.DECLINED && !respondedAt.isBefore(expiresAt)) {
            throw new IllegalArgumentException("Expired offer cannot be restored as declined");
        }
        if (status == RideOfferStatus.EXPIRED && respondedAt.isBefore(expiresAt)) {
            throw new IllegalArgumentException("Offer cannot expire before its expiration time");
        }
        if (deliveredAt != null && respondedAt != null && respondedAt.isBefore(deliveredAt)) {
            throw new IllegalArgumentException("Response cannot precede delivery");
        }
    }

    /** Creates a durable pending attempt. Its 10-second response window has not started yet. */
    public static RideOfferAttempt create(UUID matchingRoundId, UUID rideId,
                                          RideRouteSnapshot snapshot, Instant createdAt) {
        Instant at = Objects.requireNonNull(createdAt, "Creation time is required");
        UUID requiredRoundId = Objects.requireNonNull(matchingRoundId, "Matching round id is required");
        return new RideOfferAttempt(UUID.randomUUID(), requiredRoundId, rideId, snapshot,
                RideOfferStatus.PENDING, at, null, null, null);
    }

    public static RideOfferAttempt restore(UUID id, UUID matchingRoundId, UUID rideId,
                                           RideRouteSnapshot snapshot, RideOfferStatus status,
                                           Instant createdAt, Instant deliveredAt, Instant expiresAt,
                                           Instant respondedAt) {
        return new RideOfferAttempt(id, matchingRoundId, rideId, snapshot, status,
                createdAt, deliveredAt, expiresAt, respondedAt);
    }

    /** Compatibility restore for records created before delivery acknowledgement was modeled. */
    public static RideOfferAttempt restore(UUID id, UUID matchingRoundId, UUID rideId,
                                           RideRouteSnapshot snapshot, RideOfferStatus status,
                                           Instant createdAt, Instant expiresAt, Instant respondedAt) {
        Instant legacyDeliveredAt = expiresAt == null ? null : createdAt;
        return restore(id, matchingRoundId, rideId, snapshot, status, createdAt,
                legacyDeliveredAt, expiresAt, respondedAt);
    }

    /** Starts the response window once. Duplicate delivery acknowledgements never extend the deadline. */
    public RideOfferAttempt markDelivered(Instant at) {
        Instant delivered = Objects.requireNonNull(at, "Delivery time is required");
        requirePending(delivered);
        if (deliveredAt != null) return this;
        return new RideOfferAttempt(id, matchingRoundId, rideId, routeSnapshot, status,
                createdAt, delivered, delivered.plus(OFFER_TTL), null);
    }

    public RideOfferAttempt accept(Instant at) {
        Instant now = requireDeliveredAndPending(at);
        if (!now.isBefore(expiresAt)) throw new IllegalStateException("Offer has expired");
        return transition(RideOfferStatus.ACCEPTED, now);
    }

    public RideOfferAttempt decline(Instant at) {
        Instant now = requireDeliveredAndPending(at);
        if (!now.isBefore(expiresAt)) throw new IllegalStateException("Expired offer cannot be declined");
        return transition(RideOfferStatus.DECLINED, now);
    }

    public RideOfferAttempt expire(Instant at) {
        Instant now = requireDeliveredAndPending(at);
        if (now.isBefore(expiresAt)) throw new IllegalStateException("Offer has not expired yet");
        return transition(RideOfferStatus.EXPIRED, now);
    }

    /** Cancellation is allowed before delivery, for example when the passenger cancels the ride. */
    public RideOfferAttempt cancel(Instant at) {
        return transition(RideOfferStatus.CANCELLED, requirePending(at));
    }

    private Instant requireDeliveredAndPending(Instant at) {
        Instant now = requirePending(at);
        if (deliveredAt == null) throw new IllegalStateException("Offer has not been delivered yet");
        return now;
    }

    private Instant requirePending(Instant at) {
        Instant now = Objects.requireNonNull(at, "Transition time is required");
        if (status != RideOfferStatus.PENDING) throw new IllegalStateException("Offer is no longer pending");
        if (now.isBefore(createdAt)) throw new IllegalArgumentException("Transition cannot precede offer creation");
        return now;
    }

    private RideOfferAttempt transition(RideOfferStatus next, Instant at) {
        return new RideOfferAttempt(id, matchingRoundId, rideId, routeSnapshot,
                next, createdAt, deliveredAt, expiresAt, at);
    }

    public UUID id() { return id; }
    /** Empty only for attempts created before matching rounds were introduced. */
    public Optional<UUID> matchingRoundId() { return Optional.ofNullable(matchingRoundId); }
    public UUID rideId() { return rideId; }
    public UUID driverId() { return routeSnapshot.driverId(); }
    public RideRouteSnapshot routeSnapshot() { return routeSnapshot; }
    public RideOfferStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public Instant deliveredAt() { return deliveredAt; }
    public Instant expiresAt() { return expiresAt; }
    public Instant respondedAt() { return respondedAt; }
    public boolean isDelivered() { return deliveredAt != null; }
}
