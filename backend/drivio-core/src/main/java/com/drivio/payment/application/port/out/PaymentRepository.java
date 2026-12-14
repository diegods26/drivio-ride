package com.drivio.payment.application.port.out;

import com.drivio.payment.domain.Payment;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Optional<Payment> findByRideId(UUID rideId);

    Payment save(Payment payment);
}
