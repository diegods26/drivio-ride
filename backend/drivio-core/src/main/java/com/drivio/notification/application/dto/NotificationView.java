package com.drivio.notification.application.dto;

import com.drivio.notification.domain.NotificationStatus;
import com.drivio.notification.domain.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(
        UUID id, NotificationType type, String title, String body,
        UUID rideId, NotificationStatus status, Instant createdAt, Instant readAt
) {
}
