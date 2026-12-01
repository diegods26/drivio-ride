package com.drivio.payment.domain;

import com.drivio.ride.domain.valueobject.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    @Test
    void shouldSimulateSuccessfulPaymentForCompletedRide() {
        UUID rideId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();

        Payment payment = Payment.create(rideId, passengerId, Money.brl("27.50"), true);

        assertThat(payment.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.events()).extracting(PaymentEvent::type)
                .containsExactly(PaymentEventType.PAYMENT_CREATED, PaymentEventType.PAYMENT_SUCCEEDED);
    }

    @Test
    void shouldRecordFailedPayment() {
        Payment payment = Payment.create(
                UUID.randomUUID(), UUID.randomUUID(), Money.brl("27.50"), false
        );

        assertThat(payment.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.events()).extracting(PaymentEvent::type)
                .containsExactly(PaymentEventType.PAYMENT_CREATED, PaymentEventType.PAYMENT_FAILED);
    }

    @Test
    void shouldRejectNegativePaymentAmount() {
        assertThatThrownBy(() -> Payment.create(
                UUID.randomUUID(), UUID.randomUUID(), new Money(new BigDecimal("-1.00"), java.util.Currency.getInstance("BRL")), true
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }
}
