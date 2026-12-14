package com.drivio.notification.application.port.out;

import com.drivio.notification.domain.Notification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {
    List<Notification> findByRecipientId(UUID recipientId);
    Optional<Notification> findById(UUID id);
    Notification save(Notification notification);
    boolean saveIfAbsent(Notification notification);
}
