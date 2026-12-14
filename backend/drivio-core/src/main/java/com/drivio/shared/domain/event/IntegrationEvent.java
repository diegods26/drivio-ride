package com.drivio.shared.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Stable, broker-agnostic integration event envelope. The payload must be valid JSON. */
public record IntegrationEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        String aggregateType,
        UUID aggregateId,
        Instant occurredAt,
        String payloadJson,
        UUID correlationId,
        UUID causationId
) {
    public IntegrationEvent {
        Objects.requireNonNull(eventId, "Event id is required");
        eventType = requireText(eventType, "Event type is required");
        if (schemaVersion < 1) throw new IllegalArgumentException("Schema version must be positive");
        aggregateType = requireText(aggregateType, "Aggregate type is required");
        Objects.requireNonNull(aggregateId, "Aggregate id is required");
        Objects.requireNonNull(occurredAt, "Occurrence time is required");
        payloadJson = requireText(payloadJson, "Event payload JSON is required");
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value;
    }
}
