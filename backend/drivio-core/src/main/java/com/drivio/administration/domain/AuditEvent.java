package com.drivio.administration.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AuditEvent(
        UUID id,
        UUID actorId,
        AuditAction action,
        AuditTargetType targetType,
        UUID targetId,
        AuditOutcome outcome,
        String metadata,
        Instant occurredAt
) {

    public AuditEvent {
        Objects.requireNonNull(id, "Audit event id is required");
        Objects.requireNonNull(actorId, "Audit actor id is required");
        Objects.requireNonNull(action, "Audit action is required");
        Objects.requireNonNull(targetType, "Audit target type is required");
        Objects.requireNonNull(targetId, "Audit target id is required");
        Objects.requireNonNull(outcome, "Audit outcome is required");
        Objects.requireNonNull(occurredAt, "Audit occurrence time is required");
        metadata = normalizeMetadata(metadata);
    }

    public static AuditEvent create(
            UUID actorId,
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            AuditOutcome outcome,
            String metadata
    ) {
        if (outcome == AuditOutcome.FAILURE
                && (metadata == null || metadata.trim().isEmpty())) {
            throw new IllegalArgumentException("Failure audit metadata is required");
        }
        return new AuditEvent(
                UUID.randomUUID(), actorId, action, targetType, targetId,
                outcome, metadata, Instant.now()
        );
    }

    public static AuditEvent restore(
            UUID id, UUID actorId, AuditAction action, AuditTargetType targetType,
            UUID targetId, AuditOutcome outcome, String metadata, Instant occurredAt
    ) {
        return new AuditEvent(id, actorId, action, targetType, targetId, outcome, metadata, occurredAt);
    }

    private static String normalizeMetadata(String metadata) {
        if (metadata == null) return null;
        String normalized = metadata.trim();
        if (normalized.isEmpty()) return null;
        if (normalized.length() > 1000) {
            throw new IllegalArgumentException("Audit metadata is invalid");
        }
        return normalized;
    }
}
