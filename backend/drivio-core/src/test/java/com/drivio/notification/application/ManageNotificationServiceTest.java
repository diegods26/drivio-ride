package com.drivio.notification.application;

import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.application.usecase.ManageNotificationService;
import com.drivio.notification.domain.Notification;
import com.drivio.notification.domain.NotificationType;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.domain.model.RideActorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ManageNotificationServiceTest {

    private UUID recipientId;
    private CurrentRideActorProvider actorProvider;
    private NotificationRepository repository;
    private ManageNotificationService service;

    @BeforeEach
    void setUp() {
        recipientId = UUID.randomUUID();
        actorProvider = mock(CurrentRideActorProvider.class);
        repository = mock(NotificationRepository.class);
        service = new ManageNotificationService(actorProvider, repository);
        when(actorProvider.requireCurrentActor()).thenReturn(
                new CurrentRideActor(recipientId, RideActorType.PASSENGER)
        );
    }

    @Test
    void shouldListAndReadOwnNotifications() {
        Notification notification = Notification.create(
                recipientId, NotificationType.RIDE_COMPLETED,
                "Corrida concluída", "Sua corrida foi concluída", UUID.randomUUID()
        );
        when(repository.findByRecipientId(recipientId)).thenReturn(List.of(notification));
        when(repository.findById(notification.id())).thenReturn(Optional.of(notification));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.list()).hasSize(1);

        var read = service.markRead(notification.id());
        assertThat(read.status()).isEqualTo(com.drivio.notification.domain.NotificationStatus.READ);
    }

    @Test
    void shouldRejectReadingAnotherRecipientNotification() {
        Notification notification = Notification.create(
                UUID.randomUUID(), NotificationType.RIDE_COMPLETED,
                "Corrida concluída", "Sua corrida foi concluída", UUID.randomUUID()
        );
        when(repository.findById(notification.id())).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> service.markRead(notification.id()))
                .isInstanceOf(SecurityException.class);
    }
}
