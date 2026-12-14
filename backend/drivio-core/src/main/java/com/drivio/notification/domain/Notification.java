package com.drivio.notification.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Notification(
        UUID id,
        UUID recipientId,
        NotificationType type,
        String title,
        String body,
        UUID rideId,
        NotificationStatus status,
        Instant createdAt,
        Instant readAt
) {

    public Notification {
        Objects.requireNonNull(id, "Notification id is required");
        Objects.requireNonNull(recipientId, "Recipient id is required");
        Objects.requireNonNull(type, "Notification type is required");
        title = requireText(title, "Title", 120);
        body = requireText(body, "Body", 500);
        Objects.requireNonNull(status, "Notification status is required");
        Objects.requireNonNull(createdAt, "Notification creation time is required");
        if (status == NotificationStatus.READ && readAt == null) {
            throw new IllegalArgumentException("Read notification requires read time");
        }
        if (status == NotificationStatus.UNREAD && readAt != null) {
            throw new IllegalArgumentException("Unread notification cannot have read time");
        }
    }

    public static Notification create(UUID id, UUID recipientId, NotificationType type,
                                      String title, String body, UUID rideId, Instant createdAt) {
        return new Notification(id, recipientId, type, title, body, rideId,
                NotificationStatus.UNREAD, createdAt, null);
    }

    public static Notification create(
            UUID recipientId, NotificationType type, String title, String body, UUID rideId
    ) {
        Instant now = Instant.now();
        return new Notification(
                UUID.randomUUID(), recipientId, type, title, body, rideId,
                NotificationStatus.UNREAD, now, null
        );
    }

    public Notification markRead() {
        if (status == NotificationStatus.READ) {
            throw new IllegalStateException("Notification is already read");
        }
        return new Notification(
                id, recipientId, type, title, body, rideId,
                NotificationStatus.READ, createdAt, Instant.now()
        );
    }

    private static String requireText(String value, String name, int maxLength) {
        Objects.requireNonNull(value, name + " is required");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > maxLength) {
            throw new IllegalArgumentException(name + " is invalid");
        }
        return normalized;
    }
}
