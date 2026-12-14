package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.OfferDeliveryAcknowledgementResult;
import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.port.in.AcknowledgeRideOfferDeliveryUseCase;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Starts the 10-second response window only after an authenticated driver acknowledges receipt. */
@Service
public class AcknowledgeRideOfferDeliveryService implements AcknowledgeRideOfferDeliveryUseCase {

    private final RideOfferAttemptRepository attemptRepository;
    private final Clock clock;

    public AcknowledgeRideOfferDeliveryService(RideOfferAttemptRepository attemptRepository, Clock clock) {
        this.attemptRepository = attemptRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public OfferDeliveryAcknowledgementResult acknowledge(UUID offerAttemptId, UUID authenticatedDriverId) {
        RideOfferAttempt attempt = attemptRepository.findById(offerAttemptId)
                .orElseThrow(() -> rejected("OFFER_NOT_FOUND", "Offer attempt was not found"));

        if (!attempt.driverId().equals(authenticatedDriverId)) {
            throw rejected("OFFER_NOT_ASSIGNED_TO_DRIVER", "Offer attempt belongs to another driver");
        }
        // A retry after a lost ACK response returns the original deadline, even if the
        // offer has since been accepted/declined/expired; it never restarts the timer.
        if (attempt.isDelivered()) {
            return result(attempt);
        }
        if (attempt.status() != RideOfferStatus.PENDING) {
            throw rejected("OFFER_NOT_PENDING", "Offer attempt is no longer pending");
        }

        Instant deliveredAt = clock.instant();
        RideOfferAttempt delivered = attempt.markDelivered(deliveredAt);
        boolean updated = attemptRepository.markDeliveredIfPendingAndUndelivered(
                attempt.id(), authenticatedDriverId, delivered.deliveredAt(), delivered.expiresAt());

        RideOfferAttempt persisted = attemptRepository.findById(offerAttemptId)
                .orElseThrow(() -> rejected("OFFER_NOT_FOUND", "Offer attempt was not found"));

        if (!persisted.driverId().equals(authenticatedDriverId)) {
            throw rejected("OFFER_NOT_ASSIGNED_TO_DRIVER", "Offer attempt belongs to another driver");
        }
        if (persisted.isDelivered()) {
            return result(persisted);
        }
        if (!updated || persisted.status() != RideOfferStatus.PENDING) {
            throw rejected("OFFER_NOT_PENDING", "Offer attempt could not be acknowledged");
        }
        throw rejected("OFFER_DELIVERY_CONFLICT", "Offer delivery acknowledgement could not be persisted");
    }

    private static OfferDeliveryAcknowledgementResult result(RideOfferAttempt attempt) {
        return new OfferDeliveryAcknowledgementResult(
                attempt.id(), attempt.deliveredAt(), attempt.expiresAt());
    }

    private static RideOfferAcknowledgementRejectedException rejected(String code, String message) {
        return new RideOfferAcknowledgementRejectedException(code, message);
    }
}
