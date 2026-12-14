package com.drivio.payment.infrastructure.persistence.jpa;

import com.drivio.payment.application.port.out.PaymentRepository;
import com.drivio.payment.domain.Payment;
import com.drivio.payment.domain.PaymentEvent;
import com.drivio.payment.infrastructure.persistence.jpa.entity.PaymentEventJpaEntity;
import com.drivio.payment.infrastructure.persistence.jpa.entity.PaymentJpaEntity;
import com.drivio.ride.domain.valueobject.Money;
import org.springframework.stereotype.Repository;

import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PaymentJpaAdapter implements PaymentRepository {

    private final PaymentJpaRepository paymentRepository;
    private final PaymentEventJpaRepository eventRepository;

    public PaymentJpaAdapter(PaymentJpaRepository paymentRepository, PaymentEventJpaRepository eventRepository) {
        this.paymentRepository = paymentRepository;
        this.eventRepository = eventRepository;
    }

    @Override
    public Optional<Payment> findByRideId(UUID rideId) {
        return paymentRepository.findByRideId(rideId).map(this::restore);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentJpaEntity entity = paymentRepository.save(new PaymentJpaEntity(
                payment.id(), payment.rideId(), payment.passengerId(),
                payment.amount().amount(), payment.amount().currency().getCurrencyCode(),
                payment.status(), payment.createdAt()
        ));
        for (PaymentEvent event : payment.events()) {
            eventRepository.save(new PaymentEventJpaEntity(
                    event.id(), entity.getId(), event.type(), event.occurredAt()
            ));
        }
        return restore(entity);
    }

    private Payment restore(PaymentJpaEntity entity) {
        List<PaymentEvent> events = eventRepository.findByPaymentIdOrderByOccurredAtAsc(entity.getId())
                .stream()
                .map(event -> new PaymentEvent(event.getId(), event.getEventType(), event.getOccurredAt()))
                .toList();
        Money amount = new Money(entity.getAmount(), Currency.getInstance(entity.getCurrency()));
        return Payment.restore(
                entity.getId(), entity.getRideId(), entity.getPassengerId(), amount,
                entity.getStatus(), entity.getCreatedAt(), events
        );
    }
}
