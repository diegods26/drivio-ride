package com.drivio.notification.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    @Test
    void shouldCreateUnreadNotificationForRecipient() {
        Notification notification = Notification.create(
                UUID.randomUUID(), NotificationType.RIDE_COMPLETED,
                "Corrida concluída", "Sua corrida foi concluída.", UUID.randomUUID()
        );

        assertThat(notification.status()).isEqualTo(NotificationStatus.UNREAD);
        assertThat(notification.readAt()).isNull();
    }

    @Test
    void shouldMarkNotificationReadOnce() {
        Notification notification = Notification.create(
                UUID.randomUUID(), NotificationType.RIDE_COMPLETED,
                "Corrida concluída", "Sua corrida foi concluída.", UUID.randomUUID()
        );

        Notification read = notification.markRead();

        assertThat(read.status()).isEqualTo(NotificationStatus.READ);
        assertThat(read.readAt()).isNotNull();
        assertThatThrownBy(read::markRead)
                .isInstanceOf(IllegalStateException.class);
    }
}
