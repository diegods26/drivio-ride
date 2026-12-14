package com.drivio.notification.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.domain.Notification;
import com.drivio.notification.domain.NotificationStatus;
import com.drivio.notification.domain.NotificationType;
import com.drivio.rating.application.port.out.RideRatingRepository;
import com.drivio.rating.domain.RatingActor;
import com.drivio.rating.domain.RideRating;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class NotificationAndRatingJpaIntegrationTest {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private RideRatingRepository ratingRepository;
    @Autowired private RideRepository rideRepository;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void shouldPersistNotificationAndReadState() {
        UUID passengerId = createUser(Role.PASSENGER);
        Notification notification = Notification.create(
                passengerId, NotificationType.RIDE_COMPLETED,
                "Corrida concluída", "Sua corrida foi concluída.", null
        );

        Notification saved = notificationRepository.save(notification);

        assertThat(notificationRepository.findById(saved.id())).get()
                .extracting(Notification::status)
                .isEqualTo(NotificationStatus.UNREAD);
        Notification read = notificationRepository.save(saved.markRead());
        assertThat(notificationRepository.findById(read.id()).orElseThrow().readAt()).isNotNull();
    }

    @Test
    void shouldPersistIntegrationNotificationOnlyOnceForDuplicateEventDelivery() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID eventId = UUID.randomUUID();
        Notification notification = Notification.create(eventId, passengerId,
                NotificationType.RIDE_MATCHING_EXHAUSTED, "Nenhum motorista disponível",
                "Tente novamente mais tarde.", null, Instant.parse("2026-12-13T12:00:00Z"));

        assertThat(notificationRepository.saveIfAbsent(notification)).isTrue();
        assertThat(notificationRepository.saveIfAbsent(notification)).isFalse();
        assertThat(notificationRepository.findByRecipientId(passengerId)).hasSize(1);
    }

    @Test
    void shouldRejectDuplicateRatingByRideAndAuthor() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Ride ride = completedRide(passengerId, driverId);
        Ride saved = rideRepository.save(ride);

        ratingRepository.save(RideRating.create(
                saved.id(), passengerId, driverId, RatingActor.PASSENGER, 5, null
        ));

        assertThatThrownBy(() -> {
            ratingRepository.save(RideRating.create(
                    saved.id(), passengerId, driverId, RatingActor.PASSENGER, 4, null
            ));
            entityManager.flush();
        }).isInstanceOf(ConstraintViolationException.class);
    }

    private Ride completedRide(UUID passengerId, UUID driverId) {
        return Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE"))
                .beginMatching().offerTo(driverId).accept(driverId)
                .markDriverArrived(driverId).start(driverId)
                .complete(driverId, Money.brl("27.50"));
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String cpf = String.format("%011d", Math.floorMod(id.hashCode(), 1_00000000000L));
        userRepository.save(new UserJpaEntity(
                id, "Test User", "n-r-" + id + "@example.com", cpf,
                "encoded-password", role, true, now, now
        ));
        return id;
    }
}
