package com.drivio.shared.infrastructure.persistence.jpa.entity;

import com.drivio.shared.domain.model.OutboxStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_messages")
public class OutboxMessageJpaEntity {
    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;
    @Column(name = "event_type", nullable = false, length = 160) private String eventType;
    @Column(name = "schema_version", nullable = false) private int schemaVersion;
    @Column(name = "aggregate_type", nullable = false, length = 100) private String aggregateType;
    @Column(name = "aggregate_id", nullable = false) private UUID aggregateId;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Column(name = "payload_json", nullable = false, columnDefinition = "text") private String payloadJson;
    @Column(name = "correlation_id") private UUID correlationId;
    @Column(name = "causation_id") private UUID causationId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private OutboxStatus status;
    @Column(name = "attempts", nullable = false) private int attempts;
    @Column(name = "next_attempt_at", nullable = false) private Instant nextAttemptAt;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "last_error", columnDefinition = "text") private String lastError;

    protected OutboxMessageJpaEntity() { }

    public OutboxMessageJpaEntity(UUID eventId, String eventType, int schemaVersion, String aggregateType,
                                  UUID aggregateId, Instant occurredAt, String payloadJson,
                                  UUID correlationId, UUID causationId, Instant createdAt,
                                  OutboxStatus status, int attempts, Instant nextAttemptAt,
                                  Instant publishedAt, String lastError) {
        this.eventId = eventId; this.eventType = eventType; this.schemaVersion = schemaVersion;
        this.aggregateType = aggregateType; this.aggregateId = aggregateId; this.occurredAt = occurredAt;
        this.payloadJson = payloadJson; this.correlationId = correlationId; this.causationId = causationId;
        this.createdAt = createdAt; this.status = status; this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt; this.publishedAt = publishedAt; this.lastError = lastError;
    }

    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public int getSchemaVersion() { return schemaVersion; }
    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getPayloadJson() { return payloadJson; }
    public UUID getCorrelationId() { return correlationId; }
    public UUID getCausationId() { return causationId; }
    public Instant getCreatedAt() { return createdAt; }
    public OutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getLastError() { return lastError; }
}
