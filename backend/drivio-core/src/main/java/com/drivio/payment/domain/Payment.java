package com.drivio.payment.domain;

import com.drivio.ride.domain.valueobject.Money;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Payment {

    private final UUID id;
    private final UUID rideId;
    private final UUID passengerId;
    private final Money amount;
    private final PaymentStatus status;
    private final Instant createdAt;
    private final List<PaymentEvent> events;

    private Payment(
            UUID id, UUID rideId, UUID passengerId, Money amount,
            PaymentStatus status, Instant createdAt, List<PaymentEvent> events
    ) {
        this.id = Objects.requireNonNull(id, "Payment id is required");
        this.rideId = Objects.requireNonNull(rideId, "Ride id is required");
        this.passengerId = Objects.requireNonNull(passengerId, "Passenger id is required");
        this.amount = Objects.requireNonNull(amount, "Payment amount is required");
        if (amount.isNegative()) throw new IllegalArgumentException("Payment amount cannot be negative");
        if (!"BRL".equals(amount.currency().getCurrencyCode())) {
            throw new IllegalArgumentException("Payment currency must be BRL");
        }
        this.status = Objects.requireNonNull(status, "Payment status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Payment creation time is required");
        this.events = List.copyOf(events);
    }

    public static Payment create(UUID rideId, UUID passengerId, Money amount, boolean simulatedSuccess) {
        Instant now = Instant.now();
        PaymentStatus initialStatus = simulatedSuccess ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED;
        List<PaymentEvent> events = new ArrayList<>();
        events.add(new PaymentEvent(UUID.randomUUID(), PaymentEventType.PAYMENT_CREATED, now));
        events.add(new PaymentEvent(
                UUID.randomUUID(),
                simulatedSuccess ? PaymentEventType.PAYMENT_SUCCEEDED : PaymentEventType.PAYMENT_FAILED,
                now
        ));
        return new Payment(UUID.randomUUID(), rideId, passengerId, amount, initialStatus, now, events);
    }

    public static Payment restore(
            UUID id, UUID rideId, UUID passengerId, Money amount,
            PaymentStatus status, Instant createdAt, List<PaymentEvent> events
    ) {
        return new Payment(id, rideId, passengerId, amount, status, createdAt, events);
    }

    public UUID id() { return id; }
    public UUID rideId() { return rideId; }
    public UUID passengerId() { return passengerId; }
    public Money amount() { return amount; }
    public PaymentStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public List<PaymentEvent> events() { return events; }
}
