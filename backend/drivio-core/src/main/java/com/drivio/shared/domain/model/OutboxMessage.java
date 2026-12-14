package com.drivio.shared.domain.model;

import com.drivio.shared.domain.event.IntegrationEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Durable publication intent. It contains an immutable event envelope and mutable delivery metadata. */
public final class OutboxMessage {
    private final UUID eventId;
    private final String eventType;
    private final int schemaVersion;
    private final String aggregateType;
    private final UUID aggregateId;
    private final Instant occurredAt;
    private final String payloadJson;
    private final UUID correlationId;
    private final UUID causationId;
    private final Instant createdAt;
    private final OutboxStatus status;
    private final int attempts;
    private final Instant nextAttemptAt;
    private final Instant publishedAt;
    private final String lastError;

    private OutboxMessage(UUID eventId, String eventType, int schemaVersion, String aggregateType,
                          UUID aggregateId, Instant occurredAt, String payloadJson, UUID correlationId,
                          UUID causationId, Instant createdAt, OutboxStatus status, int attempts,
                          Instant nextAttemptAt, Instant publishedAt, String lastError) {
        this.eventId = Objects.requireNonNull(eventId);
        this.eventType = requireText(eventType, "Event type is required");
        if (schemaVersion < 1) throw new IllegalArgumentException("Schema version must be positive");
        this.schemaVersion = schemaVersion;
        this.aggregateType = requireText(aggregateType, "Aggregate type is required");
        this.aggregateId = Objects.requireNonNull(aggregateId);
        this.occurredAt = Objects.requireNonNull(occurredAt);
        this.payloadJson = requireText(payloadJson, "Event payload JSON is required");
        this.correlationId = correlationId;
        this.causationId = causationId;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.status = Objects.requireNonNull(status);
        if (attempts < 0) throw new IllegalArgumentException("Attempt count cannot be negative");
        this.attempts = attempts;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt);
        this.publishedAt = publishedAt;
        this.lastError = lastError;
        if (status == OutboxStatus.PUBLISHED && publishedAt == null)
            throw new IllegalArgumentException("Published message requires publishedAt");
        if (status == OutboxStatus.PENDING && publishedAt != null)
            throw new IllegalArgumentException("Pending message cannot have publishedAt");
    }

    public static OutboxMessage create(IntegrationEvent event, Instant createdAt) {
        Objects.requireNonNull(event, "Integration event is required");
        Instant persistedAt = Objects.requireNonNull(createdAt, "Creation time is required");
        return new OutboxMessage(event.eventId(), event.eventType(), event.schemaVersion(),
                event.aggregateType(), event.aggregateId(), event.occurredAt(), event.payloadJson(),
                event.correlationId(), event.causationId(), persistedAt, OutboxStatus.PENDING,
                0, persistedAt, null, null);
    }

    public static OutboxMessage restore(UUID eventId, String eventType, int schemaVersion,
                                        String aggregateType, UUID aggregateId, Instant occurredAt,
                                        String payloadJson, UUID correlationId, UUID causationId,
                                        Instant createdAt, OutboxStatus status, int attempts,
                                        Instant nextAttemptAt, Instant publishedAt, String lastError) {
        return new OutboxMessage(eventId, eventType, schemaVersion, aggregateType, aggregateId,
                occurredAt, payloadJson, correlationId, causationId, createdAt, status, attempts,
                nextAttemptAt, publishedAt, lastError);
    }

    public OutboxMessage markPublished(Instant at) {
        if (status != OutboxStatus.PENDING) throw new IllegalStateException("Only pending messages can be published");
        Instant published = Objects.requireNonNull(at, "Publication time is required");
        if (published.isBefore(createdAt)) throw new IllegalArgumentException("Publication cannot precede creation");
        return new OutboxMessage(eventId, eventType, schemaVersion, aggregateType, aggregateId,
                occurredAt, payloadJson, correlationId, causationId, createdAt, OutboxStatus.PUBLISHED,
                attempts, nextAttemptAt, published, null);
    }

    public OutboxMessage scheduleRetry(Instant retryAt, String error) {
        if (status != OutboxStatus.PENDING) throw new IllegalStateException("Only pending messages can be retried");
        Instant next = Objects.requireNonNull(retryAt, "Next attempt time is required");
        if (next.isBefore(createdAt)) throw new IllegalArgumentException("Retry cannot precede creation");
        return new OutboxMessage(eventId, eventType, schemaVersion, aggregateType, aggregateId,
                occurredAt, payloadJson, correlationId, causationId, createdAt, OutboxStatus.PENDING,
                attempts + 1, next, null, requireText(error, "Failure description is required"));
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value;
    }

    public UUID eventId() { return eventId; }
    public String eventType() { return eventType; }
    public int schemaVersion() { return schemaVersion; }
    public String aggregateType() { return aggregateType; }
    public UUID aggregateId() { return aggregateId; }
    public Instant occurredAt() { return occurredAt; }
    public String payloadJson() { return payloadJson; }
    public UUID correlationId() { return correlationId; }
    public UUID causationId() { return causationId; }
    public Instant createdAt() { return createdAt; }
    public OutboxStatus status() { return status; }
    public int attempts() { return attempts; }
    public Instant nextAttemptAt() { return nextAttemptAt; }
    public Instant publishedAt() { return publishedAt; }
    public String lastError() { return lastError; }
}
