package com.drivio.notification.infrastructure.persistence.jpa.entity;

import com.drivio.notification.domain.NotificationStatus;
import com.drivio.notification.domain.NotificationType;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class NotificationJpaEntity {
    @Id private UUID id;
    @Column(name = "recipient_id", nullable = false) private UUID recipientId;
    @Enumerated(EnumType.STRING) @Column(name = "notification_type", nullable = false) private NotificationType notificationType;
    @Column(nullable = false, length = 120) private String title;
    @Column(nullable = false, length = 500) private String body;
    @Column(name = "ride_id") private UUID rideId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private NotificationStatus status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "read_at") private Instant readAt;

    protected NotificationJpaEntity() {}

    public NotificationJpaEntity(UUID id, UUID recipientId, NotificationType notificationType,
                                 String title, String body, UUID rideId, NotificationStatus status,
                                 Instant createdAt, Instant readAt) {
        this.id=id; this.recipientId=recipientId; this.notificationType=notificationType;
        this.title=title; this.body=body; this.rideId=rideId; this.status=status;
        this.createdAt=createdAt; this.readAt=readAt;
    }

    public UUID getId() { return id; }
    public UUID getRecipientId() { return recipientId; }
    public NotificationType getNotificationType() { return notificationType; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public UUID getRideId() { return rideId; }
    public NotificationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
}
