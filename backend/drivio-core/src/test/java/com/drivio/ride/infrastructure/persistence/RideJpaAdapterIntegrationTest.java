package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class RideJpaAdapterIntegrationTest {

    @Autowired
    private RideRepository rideRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldPersistRideAndRestoreItsAggregateState() {
        UUID passengerId = createUser(Role.PASSENGER);
        Ride ride = Ride.request(passengerId, RideCategory.PREMIUM,
                new RideRoute(new Coordinate(-23.5505, -46.6333), new Coordinate(-23.5610, -46.6550)),
                new FareEstimate(Money.brl("32.80"), 8.2, "TEST_ESTIMATE"), Instant.now());

        Ride saved = rideRepository.save(ride);
        entityManager.flush();
        entityManager.clear();

        assertThat(rideRepository.findById(saved.id()))
                .get()
                .extracting(Ride::category)
                .isEqualTo(RideCategory.PREMIUM);
        assertThat(saved.route().origin()).isEqualTo(
                new Coordinate(-23.5505, -46.6333)
        );
    }

    @Test
    void shouldRejectSecondActiveRideForSamePassenger() {
        UUID passengerId = createUser(Role.PASSENGER);
        rideRepository.save(ride(passengerId));

        assertThatThrownBy(() -> {
                    rideRepository.save(ride(passengerId));
                    entityManager.flush();
                })
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void shouldPersistAndRestoreRideLifecycleTimestamps() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant requestedAt = Instant.parse("2026-12-04T10:00:00Z");
        Instant arrivedAt = requestedAt.plusSeconds(600);
        Instant startedAt = arrivedAt.plusSeconds(120);
        Instant completedAt = startedAt.plusSeconds(1800);
        Ride completed = Ride.request(passengerId,
                        new RideRoute(new Coordinate(-23.5505, -46.6333), new Coordinate(-23.5610, -46.6550)),
                        new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE"), requestedAt)
                .beginMatching(requestedAt.plusSeconds(1))
                .offerTo(driverId, requestedAt.plusSeconds(2))
                .accept(driverId, requestedAt.plusSeconds(3))
                .markDriverArrived(driverId, arrivedAt)
                .start(driverId, startedAt)
                .complete(driverId, Money.brl("27.50"), completedAt);

        Ride saved = rideRepository.save(completed);
        entityManager.flush();
        entityManager.clear();

        Ride restored = rideRepository.findById(saved.id()).orElseThrow();
        assertThat(restored.driverArrivedAt()).isEqualTo(arrivedAt);
        assertThat(restored.startedAt()).isEqualTo(startedAt);
        assertThat(restored.completedAt()).isEqualTo(completedAt);
    }

    private Ride ride(UUID passengerId) {
        return Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.5505, -46.6333),
                        new Coordinate(-23.5610, -46.6550)
                ),
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE")
        );
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        userRepository.save(new UserJpaEntity(
                id,
                "Test User",
                "ride-" + id + "@example.com",
                role == Role.PASSENGER ? "41134746059" : "52998224725",
                "encoded-password",
                role,
                true,
                now,
                now
        ));
        return id;
    }
}
