package com.drivio.administration.application.dto;

import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;

import java.time.Instant;
import java.util.UUID;

public record AuditEventView(
        UUID id, UUID actorId, AuditAction action, AuditTargetType targetType,
        UUID targetId, AuditOutcome outcome, String metadata, Instant occurredAt
) {
}
