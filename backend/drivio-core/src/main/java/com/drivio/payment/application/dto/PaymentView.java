package com.drivio.payment.application.dto;

import com.drivio.payment.domain.PaymentStatus;
import com.drivio.ride.domain.valueobject.Money;

import java.time.Instant;
import java.util.UUID;

public record PaymentView(
        UUID id,
        UUID rideId,
        UUID passengerId,
        Money amount,
        PaymentStatus status,
        Instant createdAt
) {
}
