package com.drivio.payment.infrastructure.persistence.jpa.entity;

import com.drivio.payment.domain.PaymentEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_events")
public class PaymentEventJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private PaymentEventType eventType;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected PaymentEventJpaEntity() {
    }

    public PaymentEventJpaEntity(UUID id, UUID paymentId, PaymentEventType eventType, Instant occurredAt) {
        this.id = id;
        this.paymentId = paymentId;
        this.eventType = eventType;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public PaymentEventType getEventType() { return eventType; }
    public Instant getOccurredAt() { return occurredAt; }
}
