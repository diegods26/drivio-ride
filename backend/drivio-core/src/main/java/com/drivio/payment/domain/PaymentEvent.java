package com.drivio.payment.domain;

import java.time.Instant;
import java.util.UUID;

public record PaymentEvent(UUID id, PaymentEventType type, Instant occurredAt) {

    public PaymentEvent {
        if (id == null) throw new IllegalArgumentException("Event id is required");
        if (type == null) throw new IllegalArgumentException("Event type is required");
        if (occurredAt == null) throw new IllegalArgumentException("Event occurrence is required");
    }
}
