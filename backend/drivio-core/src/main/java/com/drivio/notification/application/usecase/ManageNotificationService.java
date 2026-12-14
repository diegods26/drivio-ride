package com.drivio.notification.application.usecase;

import com.drivio.notification.application.dto.NotificationView;
import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.domain.Notification;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageNotificationService {

    private final CurrentRideActorProvider actorProvider;
    private final NotificationRepository repository;

    public ManageNotificationService(CurrentRideActorProvider actorProvider, NotificationRepository repository) {
        this.actorProvider = actorProvider;
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<NotificationView> list() {
        UUID recipientId = actorProvider.requireCurrentActor().id();
        return repository.findByRecipientId(recipientId).stream()
                .map(ManageNotificationService::toView).toList();
    }

    @Transactional
    public NotificationView markRead(UUID notificationId) {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        Notification notification = repository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found"));
        if (!notification.recipientId().equals(actor.id())) {
            throw new SecurityException("Only the notification recipient can read it");
        }
        return toView(repository.save(notification.markRead()));
    }

    @Transactional
    public NotificationView create(Notification notification) {
        return toView(repository.save(notification));
    }

    private static NotificationView toView(Notification notification) {
        return new NotificationView(
                notification.id(), notification.type(), notification.title(), notification.body(),
                notification.rideId(), notification.status(), notification.createdAt(), notification.readAt()
        );
    }
}
