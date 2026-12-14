package com.drivio.payment.infrastructure.persistence.jpa;

import com.drivio.payment.infrastructure.persistence.jpa.entity.PaymentEventJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentEventJpaRepository extends JpaRepository<PaymentEventJpaEntity, UUID> {

    List<PaymentEventJpaEntity> findByPaymentIdOrderByOccurredAtAsc(UUID paymentId);
}
