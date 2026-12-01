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
    private final RideRoute route;
    private final FareEstimate fareEstimate;
    private final Money actualFare;
    private final String cancellationReason;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final long version;

    private Ride(
            UUID id,
            UUID passengerId,
            UUID driverId,
            RideStatus status,
            RideRoute route,
            FareEstimate fareEstimate,
            Money actualFare,
            String cancellationReason,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "Ride id is required");
        this.passengerId = Objects.requireNonNull(passengerId, "Passenger id is required");
        this.driverId = driverId;
        this.status = Objects.requireNonNull(status, "Ride status is required");
        this.route = Objects.requireNonNull(route, "Ride route is required");
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "Fare estimate is required");
        this.actualFare = actualFare;
        this.cancellationReason = cancellationReason;
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Update time is required");
        if (version < 0) {
            throw new IllegalArgumentException("Ride version cannot be negative");
        }
        this.version = version;
        validateState();
    }

    public static Ride request(UUID passengerId, RideRoute route, FareEstimate fareEstimate) {
        Instant now = Instant.now();
        return new Ride(
                UUID.randomUUID(), passengerId, null, RideStatus.REQUESTED,
                route, fareEstimate, null, null, now, now, 0
        );
    }

    public static Ride restore(
            UUID id,
            UUID passengerId,
            UUID driverId,
            RideStatus status,
            RideRoute route,
            FareEstimate fareEstimate,
            Money actualFare,
            String cancellationReason,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new Ride(
                id, passengerId, driverId, status, route, fareEstimate, actualFare,
                cancellationReason, createdAt, updatedAt, version
        );
    }

    public Ride beginMatching() {
        requireStatus(RideStatus.REQUESTED);
        return transition(RideStatus.MATCHING, driverId, actualFare, cancellationReason);
    }

    public Ride offerTo(UUID offeredDriverId) {
        requireStatus(RideStatus.MATCHING);
        Objects.requireNonNull(offeredDriverId, "Offered driver id is required");
        if (driverId != null) {
            throw new IllegalStateException("Ride already has an outstanding driver offer");
        }
        return transition(RideStatus.MATCHING, offeredDriverId, actualFare, cancellationReason);
    }

    public Ride accept(UUID acceptingDriverId) {
        requireStatus(RideStatus.MATCHING);
        requireAssignedDriver(acceptingDriverId);
        return transition(RideStatus.ACCEPTED, driverId, actualFare, cancellationReason);
    }

    public Ride markDriverArrived(UUID actingDriverId) {
        requireStatus(RideStatus.ACCEPTED);
        requireAssignedDriver(actingDriverId);
        return transition(RideStatus.DRIVER_ARRIVED, driverId, actualFare, cancellationReason);
    }

    public Ride start(UUID actingDriverId) {
        requireStatus(RideStatus.DRIVER_ARRIVED);
        requireAssignedDriver(actingDriverId);
        return transition(RideStatus.IN_PROGRESS, driverId, actualFare, cancellationReason);
    }

    public Ride complete(UUID actingDriverId, Money finalFare) {
        requireStatus(RideStatus.IN_PROGRESS);
        requireAssignedDriver(actingDriverId);
        Objects.requireNonNull(finalFare, "Final fare is required");
        if (finalFare.isNegative()) {
            throw new IllegalArgumentException("Final fare cannot be negative");
        }
        if (!fareEstimate.fare().currency().equals(finalFare.currency())) {
            throw new IllegalArgumentException("Final fare currency differs from estimate currency");
        }
        return transition(RideStatus.COMPLETED, driverId, finalFare, cancellationReason);
    }

    public Ride cancelByPassenger(UUID actingPassengerId, String reason) {
        requireOwner(actingPassengerId);
        if (status != RideStatus.REQUESTED
                && status != RideStatus.MATCHING
                && status != RideStatus.ACCEPTED
                && status != RideStatus.DRIVER_ARRIVED) {
            throw new IllegalStateException("Passenger cannot cancel a ride in its current state");
        }
        return transition(RideStatus.CANCELLED, driverId, actualFare, requireReason(reason));
    }

    public Ride cancelByDriver(UUID actingDriverId, String reason) {
        requireAssignedDriver(actingDriverId);
        if (status != RideStatus.ACCEPTED && status != RideStatus.DRIVER_ARRIVED) {
            throw new IllegalStateException("Driver cannot cancel a ride in its current state");
        }
        return transition(RideStatus.CANCELLED, driverId, actualFare, requireReason(reason));
    }

    public Ride expire() {
        if (status != RideStatus.REQUESTED && status != RideStatus.MATCHING) {
            throw new IllegalStateException("Only unmatched rides can expire");
        }
        return transition(RideStatus.EXPIRED, driverId, actualFare, cancellationReason);
    }

    public Ride fail() {
        requireNonTerminal();
        return transition(RideStatus.FAILED, driverId, actualFare, cancellationReason);
    }

    private Ride transition(
            RideStatus nextStatus,
            UUID nextDriverId,
            Money nextActualFare,
            String nextCancellationReason
    ) {
        return new Ride(
                id,
                passengerId,
                nextDriverId,
                nextStatus,
                route,
                fareEstimate,
                nextActualFare,
                nextCancellationReason,
                createdAt,
                Instant.now(),
                version + 1
        );
    }

    private void validateState() {
        if ((status == RideStatus.ACCEPTED
                || status == RideStatus.DRIVER_ARRIVED
                || status == RideStatus.IN_PROGRESS
                || status == RideStatus.COMPLETED)
                && driverId == null) {
            throw new IllegalArgumentException("Ride state requires an assigned driver");
        }
        if (status == RideStatus.COMPLETED && actualFare == null) {
            throw new IllegalArgumentException("Completed ride requires a final fare");
        }
        if (status == RideStatus.CANCELLED && cancellationReason == null) {
            throw new IllegalArgumentException("Cancelled ride requires a reason");
        }
    }

    private void requireStatus(RideStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Ride transition is invalid from current state");
        }
    }

    private void requireAssignedDriver(UUID actingDriverId) {
        Objects.requireNonNull(actingDriverId, "Driver id is required");
        if (!actingDriverId.equals(driverId)) {
            throw new SecurityException("Only the assigned driver can change this ride");
        }
    }

    private void requireOwner(UUID actingPassengerId) {
        Objects.requireNonNull(actingPassengerId, "Passenger id is required");
        if (!passengerId.equals(actingPassengerId)) {
            throw new SecurityException("Only the ride owner can change this ride");
        }
    }

    private void requireNonTerminal() {
        if (status == RideStatus.COMPLETED
                || status == RideStatus.CANCELLED
                || status == RideStatus.EXPIRED
                || status == RideStatus.FAILED) {
            throw new IllegalStateException("Terminal ride cannot transition");
        }
    }

    private static String requireReason(String reason) {
        Objects.requireNonNull(reason, "Cancellation reason is required");
        String normalized = reason.trim();
        if (normalized.isEmpty() || normalized.length() > 200) {
            throw new IllegalArgumentException("Cancellation reason is invalid");
        }
        return normalized;
    }

    public UUID id() { return id; }
    public UUID passengerId() { return passengerId; }
    public UUID driverId() { return driverId; }
    public RideStatus status() { return status; }
    public RideRoute route() { return route; }
    public FareEstimate fareEstimate() { return fareEstimate; }
    public Money actualFare() { return actualFare; }
    public String cancellationReason() { return cancellationReason; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    @Override
    public String toString() {
        return "Ride[id=" + id + ", passengerId=" + passengerId + ", driverId=" + driverId
                + ", status=" + status + ", createdAt=" + createdAt + "]";
    }
}
