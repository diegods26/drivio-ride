package com.drivio.payment.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.payment.application.port.out.PaymentRepository;
import com.drivio.payment.domain.Payment;
import com.drivio.payment.domain.PaymentStatus;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class PaymentJpaAdapterIntegrationTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RideRepository rideRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Test
    void shouldPersistPaymentAndRestoreSuccessEvents() {
        UUID passengerId = createUser(Role.PASSENGER);
        Ride ride = completedRide(passengerId);
        Ride savedRide = rideRepository.save(ride);
        Payment payment = Payment.create(savedRide.id(), passengerId, Money.brl("27.50"), true);

        Payment saved = paymentRepository.save(payment);

        assertThat(paymentRepository.findByRideId(savedRide.id())).get()
                .extracting(Payment::status)
                .isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(paymentRepository.findByRideId(savedRide.id()).orElseThrow().events()).hasSize(2);
    }

    private Ride completedRide(UUID passengerId) {
        UUID driverId = createUser(Role.DRIVER);
        return Ride.request(
                passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId).accept(driverId)
                .markDriverArrived(driverId).start(driverId)
                .complete(driverId, Money.brl("27.50"));
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String cpf = String.format("%011d", Math.floorMod(id.hashCode(), 1_00000000000L));
        userRepository.save(new UserJpaEntity(
                id, "Test User", "payment-" + id + "@example.com", cpf,
                "encoded-password", role, true, now, now
        ));
        return id;
    }
}
