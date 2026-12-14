package com.drivio.administration.infrastructure.persistence.jpa.entity;

import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "administration_audit_events")
public class AdministrationAuditJpaEntity {
    @Id private UUID id;
    @Column(name="actor_id", nullable=false) private UUID actorId;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=40) private AuditAction action;
    @Enumerated(EnumType.STRING) @Column(name="target_type", nullable=false, length=30) private AuditTargetType targetType;
    @Column(name="target_id", nullable=false) private UUID targetId;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=10) private AuditOutcome outcome;
    @Column(length=1000) private String metadata;
    @Column(name="occurred_at", nullable=false) private Instant occurredAt;

    protected AdministrationAuditJpaEntity() {}

    public AdministrationAuditJpaEntity(UUID id, UUID actorId, AuditAction action,
                                        AuditTargetType targetType, UUID targetId,
                                        AuditOutcome outcome, String metadata, Instant occurredAt) {
        this.id=id; this.actorId=actorId; this.action=action; this.targetType=targetType;
        this.targetId=targetId; this.outcome=outcome; this.metadata=metadata; this.occurredAt=occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getActorId() { return actorId; }
    public AuditAction getAction() { return action; }
    public AuditTargetType getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public AuditOutcome getOutcome() { return outcome; }
    public String getMetadata() { return metadata; }
    public Instant getOccurredAt() { return occurredAt; }
}
