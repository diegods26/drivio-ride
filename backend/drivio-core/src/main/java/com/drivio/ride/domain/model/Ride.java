package com.drivio.ride.domain.model;

import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Ride {
    private final UUID id;
    private final UUID passengerId;
    private final UUID driverId;
    private final RideStatus status;
    private final RideCategory category;
    private final RideRoute route;
    private final FareEstimate fareEstimate;
    private final Money actualFare;
    private final String cancellationReason;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant driverArrivedAt;
    private final Instant startedAt;
    private final Instant completedAt;
    private final long version;

    private Ride(UUID id, UUID passengerId, UUID driverId, RideStatus status, RideCategory category, RideRoute route,
                 FareEstimate fareEstimate, Money actualFare, String cancellationReason,
                 Instant createdAt, Instant updatedAt, Instant driverArrivedAt,
                 Instant startedAt, Instant completedAt, long version) {
        this.id = Objects.requireNonNull(id, "Ride id is required");
        this.passengerId = Objects.requireNonNull(passengerId, "Passenger id is required");
        this.driverId = driverId;
        this.status = Objects.requireNonNull(status, "Ride status is required");
        this.category = Objects.requireNonNull(category, "Ride category is required");
        this.route = Objects.requireNonNull(route, "Ride route is required");
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "Fare estimate is required");
        this.actualFare = actualFare;
        this.cancellationReason = cancellationReason;
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Update time is required");
        this.driverArrivedAt = driverArrivedAt;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        if (version < 0) throw new IllegalArgumentException("Ride version cannot be negative");
        this.version = version;
        validateState();
    }

    public static Ride request(UUID passengerId, RideRoute route, FareEstimate fareEstimate, Instant requestedAt) {
        return request(passengerId, RideCategory.STANDARD, route, fareEstimate, requestedAt);
    }

    public static Ride request(UUID passengerId, RideCategory category, RideRoute route,
                               FareEstimate fareEstimate, Instant requestedAt) {
        Instant now = Objects.requireNonNull(requestedAt, "Request time is required");
        return new Ride(UUID.randomUUID(), passengerId, null, RideStatus.REQUESTED, category,
                route, fareEstimate, null, null, now, now, null, null, null, 0);
    }

    /** Compatibility factory; production use cases should pass an injected Clock instant. */
    public static Ride request(UUID passengerId, RideRoute route, FareEstimate fareEstimate) {
        return request(passengerId, route, fareEstimate, Instant.now());
    }

    public static Ride restore(UUID id, UUID passengerId, UUID driverId, RideStatus status,
                               RideRoute route, FareEstimate fareEstimate, Money actualFare,
                               String cancellationReason, Instant createdAt, Instant updatedAt,
                               Instant driverArrivedAt, Instant startedAt, Instant completedAt, long version) {
        return restore(id, passengerId, driverId, status, RideCategory.STANDARD, route, fareEstimate,
                actualFare, cancellationReason, createdAt, updatedAt, driverArrivedAt, startedAt, completedAt, version);
    }

    public static Ride restore(UUID id, UUID passengerId, UUID driverId, RideStatus status, RideCategory category,
                               RideRoute route, FareEstimate fareEstimate, Money actualFare,
                               String cancellationReason, Instant createdAt, Instant updatedAt,
                               Instant driverArrivedAt, Instant startedAt, Instant completedAt, long version) {
        return new Ride(id, passengerId, driverId, status, category, route, fareEstimate, actualFare,
                cancellationReason, createdAt, updatedAt, driverArrivedAt, startedAt, completedAt, version);
    }

    /** Compatibility restore for callers predating explicit lifecycle timestamps. */
    public static Ride restore(UUID id, UUID passengerId, UUID driverId, RideStatus status,
                               RideRoute route, FareEstimate fareEstimate, Money actualFare,
                               String cancellationReason, Instant createdAt, Instant updatedAt, long version) {
        Instant arrivedAt = requiresArrival(status) ? updatedAt : null;
        Instant tripStartedAt = requiresStart(status) ? updatedAt : null;
        Instant tripCompletedAt = status == RideStatus.COMPLETED ? updatedAt : null;
        return restore(id, passengerId, driverId, status, route, fareEstimate, actualFare,
                cancellationReason, createdAt, updatedAt, arrivedAt, tripStartedAt, tripCompletedAt, version);
    }

    public Ride beginMatching(Instant at) {
        requireStatus(RideStatus.REQUESTED);
        return transition(RideStatus.MATCHING, driverId, actualFare, cancellationReason, at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride beginMatching() { return beginMatching(Instant.now()); }

    public Ride offerTo(UUID offeredDriverId, Instant at) {
        requireStatus(RideStatus.MATCHING);
        Objects.requireNonNull(offeredDriverId, "Offered driver id is required");
        if (driverId != null) throw new IllegalStateException("Ride already has an outstanding driver offer");
        return transition(RideStatus.MATCHING, offeredDriverId, actualFare, cancellationReason, at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride offerTo(UUID offeredDriverId) { return offerTo(offeredDriverId, Instant.now()); }

    public Ride accept(UUID acceptingDriverId, Instant at) {
        requireStatus(RideStatus.MATCHING);
        requireAssignedDriver(acceptingDriverId);
        return transition(RideStatus.ACCEPTED, driverId, actualFare, cancellationReason, at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride accept(UUID acceptingDriverId) { return accept(acceptingDriverId, Instant.now()); }

    public Ride markDriverArrived(UUID actingDriverId, Instant at) {
        requireStatus(RideStatus.ACCEPTED);
        requireAssignedDriver(actingDriverId);
        Instant timestamp = Objects.requireNonNull(at, "Driver arrival time is required");
        return transition(RideStatus.DRIVER_ARRIVED, driverId, actualFare, cancellationReason, timestamp,
                timestamp, startedAt, completedAt);
    }
    public Ride markDriverArrived(UUID actingDriverId) { return markDriverArrived(actingDriverId, Instant.now()); }

    public Ride start(UUID actingDriverId, Instant at) {
        requireStatus(RideStatus.DRIVER_ARRIVED);
        requireAssignedDriver(actingDriverId);
        Instant timestamp = Objects.requireNonNull(at, "Trip start time is required");
        if (timestamp.isBefore(driverArrivedAt)) throw new IllegalArgumentException("Trip cannot start before driver arrival");
        return transition(RideStatus.IN_PROGRESS, driverId, actualFare, cancellationReason, timestamp,
                driverArrivedAt, timestamp, completedAt);
    }
    public Ride start(UUID actingDriverId) { return start(actingDriverId, Instant.now()); }

    public Ride complete(UUID actingDriverId, Money finalFare, Instant at) {
        requireStatus(RideStatus.IN_PROGRESS);
        requireAssignedDriver(actingDriverId);
        Objects.requireNonNull(finalFare, "Final fare is required");
        if (finalFare.isNegative()) throw new IllegalArgumentException("Final fare cannot be negative");
        if (!fareEstimate.fare().currency().equals(finalFare.currency()))
            throw new IllegalArgumentException("Final fare currency differs from estimate currency");
        Instant timestamp = Objects.requireNonNull(at, "Trip completion time is required");
        if (timestamp.isBefore(startedAt)) throw new IllegalArgumentException("Trip cannot complete before it starts");
        return transition(RideStatus.COMPLETED, driverId, finalFare, cancellationReason, timestamp,
                driverArrivedAt, startedAt, timestamp);
    }
    public Ride complete(UUID actingDriverId, Money finalFare) { return complete(actingDriverId, finalFare, Instant.now()); }

    public Ride cancelByPassenger(UUID actorId, String reason, Instant at) {
        requireOwner(actorId);
        if (status != RideStatus.REQUESTED && status != RideStatus.MATCHING
                && status != RideStatus.ACCEPTED && status != RideStatus.DRIVER_ARRIVED)
            throw new IllegalStateException("Passenger cannot cancel a ride in its current state");
        return transition(RideStatus.CANCELLED, driverId, actualFare, requireReason(reason), at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride cancelByPassenger(UUID actorId, String reason) { return cancelByPassenger(actorId, reason, Instant.now()); }

    public Ride cancelByDriver(UUID actorId, String reason, Instant at) {
        requireAssignedDriver(actorId);
        if (status != RideStatus.ACCEPTED && status != RideStatus.DRIVER_ARRIVED)
            throw new IllegalStateException("Driver cannot cancel a ride in its current state");
        return transition(RideStatus.CANCELLED, driverId, actualFare, requireReason(reason), at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride cancelByDriver(UUID actorId, String reason) { return cancelByDriver(actorId, reason, Instant.now()); }

    public Ride expire(Instant at) {
        if (status != RideStatus.REQUESTED && status != RideStatus.MATCHING)
            throw new IllegalStateException("Only unmatched rides can expire");
        return transition(RideStatus.EXPIRED, driverId, actualFare, cancellationReason, at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride expire() { return expire(Instant.now()); }

    public Ride fail(Instant at) {
        requireNonTerminal();
        return transition(RideStatus.FAILED, driverId, actualFare, cancellationReason, at,
                driverArrivedAt, startedAt, completedAt);
    }
    public Ride fail() { return fail(Instant.now()); }

    private Ride transition(RideStatus nextStatus, UUID nextDriverId, Money nextActualFare,
                            String nextCancellationReason, Instant at, Instant arrivedAt,
                            Instant tripStartedAt, Instant tripCompletedAt) {
        Instant timestamp = Objects.requireNonNull(at, "Transition time is required");
        if (timestamp.isBefore(updatedAt)) throw new IllegalArgumentException("Ride transition time cannot precede its previous update");
        return new Ride(id, passengerId, nextDriverId, nextStatus, category, route, fareEstimate, nextActualFare,
                nextCancellationReason, createdAt, timestamp, arrivedAt, tripStartedAt, tripCompletedAt, version + 1);
    }

    private void validateState() {
        if ((status == RideStatus.ACCEPTED || status == RideStatus.DRIVER_ARRIVED
                || status == RideStatus.IN_PROGRESS || status == RideStatus.COMPLETED) && driverId == null)
            throw new IllegalArgumentException("Ride state requires an assigned driver");
        if (status == RideStatus.COMPLETED && actualFare == null)
            throw new IllegalArgumentException("Completed ride requires a final fare");
        if (status == RideStatus.CANCELLED && cancellationReason == null)
            throw new IllegalArgumentException("Cancelled ride requires a reason");
        if (requiresArrival(status) && driverArrivedAt == null)
            throw new IllegalArgumentException("Ride state requires driver arrival time");
        if (requiresStart(status) && startedAt == null)
            throw new IllegalArgumentException("Ride state requires trip start time");
        if (status == RideStatus.COMPLETED && completedAt == null)
            throw new IllegalArgumentException("Completed ride requires completion time");
        if (driverArrivedAt != null && driverArrivedAt.isBefore(createdAt))
            throw new IllegalArgumentException("Driver arrival cannot precede ride creation");
        if (startedAt != null && (driverArrivedAt == null || startedAt.isBefore(driverArrivedAt)))
            throw new IllegalArgumentException("Trip start cannot precede driver arrival");
        if (completedAt != null && (startedAt == null || completedAt.isBefore(startedAt)))
            throw new IllegalArgumentException("Trip completion cannot precede trip start");
        if ((driverArrivedAt != null && driverArrivedAt.isAfter(updatedAt))
                || (startedAt != null && startedAt.isAfter(updatedAt))
                || (completedAt != null && completedAt.isAfter(updatedAt)))
            throw new IllegalArgumentException("Lifecycle timestamps cannot be after last update");
    }

    private static boolean requiresArrival(RideStatus s) {
        return s == RideStatus.DRIVER_ARRIVED || s == RideStatus.IN_PROGRESS || s == RideStatus.COMPLETED;
    }
    private static boolean requiresStart(RideStatus s) { return s == RideStatus.IN_PROGRESS || s == RideStatus.COMPLETED; }
    private void requireStatus(RideStatus expected) {
        if (status != expected) throw new IllegalStateException("Ride transition is invalid from current state");
    }
    private void requireAssignedDriver(UUID actorId) {
        Objects.requireNonNull(actorId, "Driver id is required");
        if (!actorId.equals(driverId)) throw new SecurityException("Only the assigned driver can change this ride");
    }
    private void requireOwner(UUID actorId) {
        Objects.requireNonNull(actorId, "Passenger id is required");
        if (!passengerId.equals(actorId)) throw new SecurityException("Only the ride owner can change this ride");
    }
    private void requireNonTerminal() {
        if (status == RideStatus.COMPLETED || status == RideStatus.CANCELLED
                || status == RideStatus.EXPIRED || status == RideStatus.FAILED)
            throw new IllegalStateException("Terminal ride cannot transition");
    }
    private static String requireReason(String reason) {
        Objects.requireNonNull(reason, "Cancellation reason is required");
        String normalized = reason.trim();
        if (normalized.isEmpty() || normalized.length() > 200) throw new IllegalArgumentException("Cancellation reason is invalid");
        return normalized;
    }

    public UUID id() { return id; }
    public UUID passengerId() { return passengerId; }
    public UUID driverId() { return driverId; }
    public RideStatus status() { return status; }
    public RideCategory category() { return category; }
    public RideRoute route() { return route; }
    public FareEstimate fareEstimate() { return fareEstimate; }
    public Money actualFare() { return actualFare; }
    public String cancellationReason() { return cancellationReason; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public Instant driverArrivedAt() { return driverArrivedAt; }
    public Instant startedAt() { return startedAt; }
    public Instant completedAt() { return completedAt; }
    public long version() { return version; }

    @Override public String toString() {
        return "Ride[id=" + id + ", passengerId=" + passengerId + ", driverId=" + driverId
                + ", status=" + status + ", category=" + category + ", createdAt=" + createdAt + "]";
    }
}
