package com.drivio.notification.infrastructure.persistence.jpa;

import com.drivio.notification.infrastructure.persistence.jpa.entity.NotificationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

import java.util.List;
import java.util.UUID;

public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, UUID> {
    List<NotificationJpaEntity> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId);

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO notifications (id, recipient_id, notification_type, title, body, ride_id, status, created_at, read_at) "
            + "VALUES (:id, :recipientId, :type, :title, :body, :rideId, :status, :createdAt, NULL) "
            + "ON CONFLICT (id) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("recipientId") UUID recipientId,
                       @Param("type") String type, @Param("title") String title,
                       @Param("body") String body, @Param("rideId") UUID rideId,
                       @Param("status") String status, @Param("createdAt") Instant createdAt);
}
