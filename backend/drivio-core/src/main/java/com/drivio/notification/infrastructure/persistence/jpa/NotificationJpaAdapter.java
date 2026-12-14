package com.drivio.notification.infrastructure.persistence.jpa;

import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.domain.Notification;
import com.drivio.notification.infrastructure.persistence.jpa.entity.NotificationJpaEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NotificationJpaAdapter implements NotificationRepository {
    private final NotificationJpaRepository repository;

    public NotificationJpaAdapter(NotificationJpaRepository repository) { this.repository = repository; }

    @Override
    public List<Notification> findByRecipientId(UUID recipientId) {
        return repository.findByRecipientIdOrderByCreatedAtDesc(recipientId).stream().map(this::restore).toList();
    }

    @Override
    public Optional<Notification> findById(UUID id) {
        return repository.findById(id).map(this::restore);
    }

    @Override
    public Notification save(Notification notification) {
        repository.save(new NotificationJpaEntity(
                notification.id(), notification.recipientId(), notification.type(), notification.title(),
                notification.body(), notification.rideId(), notification.status(),
                notification.createdAt(), notification.readAt()
        ));
        return notification;
    }

    @Override
    public boolean saveIfAbsent(Notification notification) {
        return repository.insertIfAbsent(notification.id(), notification.recipientId(),
                notification.type().name(), notification.title(), notification.body(),
                notification.rideId(), notification.status().name(), notification.createdAt()) == 1;
    }

    private Notification restore(NotificationJpaEntity entity) {
        return new Notification(entity.getId(), entity.getRecipientId(), entity.getNotificationType(),
                entity.getTitle(), entity.getBody(), entity.getRideId(), entity.getStatus(),
                entity.getCreatedAt(), entity.getReadAt());
    }
}
