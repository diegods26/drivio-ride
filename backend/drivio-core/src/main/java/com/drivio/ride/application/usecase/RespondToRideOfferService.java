package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.RideOfferResponseResult;
import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.port.in.RespondToRideOfferUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferDecision;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.domain.event.IntegrationEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Records driver decisions with database-side conditional updates. Acceptance assigns the ride
 * and accepts the attempt in one PostgreSQL statement, so concurrent drivers cannot both win.
 */
@Service
public class RespondToRideOfferService implements RespondToRideOfferUseCase {

    private final RideOfferAttemptRepository attemptRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final RideRepository rideRepository;
    private final IntegrationEventPublisher eventPublisher;
    private final Clock clock;

    public RespondToRideOfferService(
            RideOfferAttemptRepository attemptRepository,
            MatchingRoundRepository matchingRoundRepository,
            RideRepository rideRepository,
            IntegrationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.rideRepository = rideRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RideOfferResponseResult respond(UUID offerAttemptId, UUID authenticatedDriverId,
                                           RideOfferDecision decision) {
        if (decision == null) throw rejected("INVALID_OFFER_DECISION", "Offer decision is required");
        RideOfferAttempt attempt = findAttempt(offerAttemptId);
        requireAssignedDriver(attempt, authenticatedDriverId);

        RideOfferStatus desiredStatus = decision == RideOfferDecision.ACCEPT
                ? RideOfferStatus.ACCEPTED : RideOfferStatus.DECLINED;
        if (attempt.status() == desiredStatus) {
            return result(attempt, true);
        }
        if (attempt.status() != RideOfferStatus.PENDING) {
            throw rejected("OFFER_NOT_PENDING", "Offer is no longer available for a response");
        }
        if (!attempt.isDelivered()) {
            throw rejected("OFFER_NOT_DELIVERED", "Offer delivery has not been acknowledged by this device");
        }

        Instant now = clock.instant();
        if (attempt.expiresAt() == null || !now.isBefore(attempt.expiresAt())) {
            throw rejected("OFFER_EXPIRED", "The 10-second offer response window has elapsed");
        }

        if (decision == RideOfferDecision.ACCEPT) {
            boolean accepted = attemptRepository.acceptAndAssignRide(offerAttemptId, authenticatedDriverId, now);
            if (!accepted) {
                RideOfferAttempt current = findAttempt(offerAttemptId);
                if (current.status() == RideOfferStatus.ACCEPTED
                        && current.driverId().equals(authenticatedDriverId)) {
                    return result(current, true);
                }
                throw rejected("OFFER_ALREADY_CLAIMED", "Ride has already been accepted or is no longer available");
            }

            RideOfferAttempt acceptedAttempt = findAttempt(offerAttemptId);
            UUID roundId = acceptedAttempt.matchingRoundId()
                    .orElseThrow(() -> new IllegalStateException("Offer has no matching round"));
            MatchingRound round = matchingRoundRepository.findById(roundId)
                    .orElseThrow(() -> new IllegalStateException("Matching round was not found"));
            matchingRoundRepository.save(round.accept(now));
            publishRideAccepted(acceptedAttempt, authenticatedDriverId, now);
            return result(acceptedAttempt, false);
        }

        boolean declined = attemptRepository.declineIfPendingAndUnexpired(
                offerAttemptId, authenticatedDriverId, now);
        if (!declined) {
            RideOfferAttempt current = findAttempt(offerAttemptId);
            if (current.status() == RideOfferStatus.DECLINED
                    && current.driverId().equals(authenticatedDriverId)) {
                return result(current, true);
            }
            throw rejected("OFFER_RESPONSE_CONFLICT", "Offer could not be declined because its state changed");
        }

        RideOfferAttempt declinedAttempt = findAttempt(offerAttemptId);
        publishContinuationRequested(declinedAttempt, now, "DRIVER_DECLINED");
        return result(declinedAttempt, false);
    }

    /** Called by the expiration scheduler; the database deadline remains authoritative. */
    @Transactional
    public boolean expire(UUID offerAttemptId, UUID claimToken) {

        if (!attemptRepository.expireIfDue(offerAttemptId, claimToken)) {
            return false;
        }

        Instant now = clock.instant();

        RideOfferAttempt expired = findAttempt(offerAttemptId);

        publishContinuationRequested(
                expired,
                now,
                "RESPONSE_WINDOW_EXPIRED"
        );

        return true;
    }
    private void publishRideAccepted(RideOfferAttempt attempt, UUID driverId, Instant now) {
        var ride = rideRepository.findById(attempt.rideId())
                .orElseThrow(() -> new IllegalStateException("Accepted ride was not found"));
        String payload = "{"
                + "\"rideId\":\"" + ride.id() + "\","
                + "\"passengerId\":\"" + ride.passengerId() + "\","
                + "\"driverId\":\"" + driverId + "\""
                + "}";
        eventPublisher.publish(new IntegrationEvent(
                UUID.randomUUID(), "RideAccepted", 1, "Ride", ride.id(), now,
                payload, ride.id(), attempt.id()));
    }

    private void publishContinuationRequested(RideOfferAttempt attempt, Instant now, String reason) {
        UUID roundId = attempt.matchingRoundId()
                .orElseThrow(() -> new IllegalStateException("Offer has no matching round"));
        String payload = "{"
                + "\"rideId\":\"" + attempt.rideId() + "\","
                + "\"matchingRoundId\":\"" + roundId + "\","
                + "\"offerAttemptId\":\"" + attempt.id() + "\","
                + "\"reason\":\"" + reason + "\""
                + "}";
        eventPublisher.publish(new IntegrationEvent(
                UUID.randomUUID(), "RideOfferResponseRecorded", 1,
                "RideOfferAttempt", attempt.id(), now, payload, attempt.rideId(), null));
    }

    private RideOfferAttempt findAttempt(UUID id) {
        return attemptRepository.findById(id)
                .orElseThrow(() -> rejected("OFFER_NOT_FOUND", "Offer attempt was not found"));
    }

    private static void requireAssignedDriver(RideOfferAttempt attempt, UUID driverId) {
        if (driverId == null || !attempt.driverId().equals(driverId)) {
            throw rejected("OFFER_NOT_ASSIGNED_TO_DRIVER", "Offer attempt belongs to another driver");
        }
    }

    private static RideOfferResponseResult result(RideOfferAttempt attempt, boolean idempotent) {
        return new RideOfferResponseResult(attempt.id(), attempt.rideId(), attempt.status(),
                attempt.respondedAt(), idempotent);
    }

    private static RideOfferAcknowledgementRejectedException rejected(String code, String message) {
        return new RideOfferAcknowledgementRejectedException(code, message);
    }
}
