package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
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
        Ride ride = ride(passengerId);

        Ride saved = rideRepository.save(ride);

        assertThat(rideRepository.findById(saved.id()))
                .get()
                .extracting(Ride::status)
                .isEqualTo(saved.status());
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
                "41134746059",
                "encoded-password",
                role,
                true,
                now,
                now
        ));
        return id;
    }
}
