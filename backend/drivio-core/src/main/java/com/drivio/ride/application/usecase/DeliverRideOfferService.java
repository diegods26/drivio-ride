package com.drivio.ride.application.usecase;

import com.drivio.ride.application.dto.DriverRideOfferMessage;
import com.drivio.ride.application.port.in.DeliverRideOfferUseCase;
import com.drivio.ride.application.port.out.DriverOfferRecipientQuery;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideOfferDeliveryGateway;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.model.RideStatus;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dispatches offers outside a database transaction. The durable dispatch claim prevents
 * concurrent Kafka delivery and recovery-job executions from flooding the driver's device.
 */
@Service
public class DeliverRideOfferService implements DeliverRideOfferUseCase {

    private static final Logger log = LoggerFactory.getLogger(DeliverRideOfferService.class);
    private static final Duration DISPATCH_RETRY_INTERVAL = Duration.ofSeconds(3);
    private static final int RECOVERY_BATCH_SIZE = 50;

    private final RideOfferAttemptRepository attemptRepository;
    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final DriverOfferRecipientQuery recipientQuery;
    private final RideOfferDeliveryGateway deliveryGateway;
    private final Clock clock;

    public DeliverRideOfferService(
            RideOfferAttemptRepository attemptRepository,
            RideRepository rideRepository,
            MatchingRoundRepository matchingRoundRepository,
            DriverOfferRecipientQuery recipientQuery,
            RideOfferDeliveryGateway deliveryGateway,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.recipientQuery = recipientQuery;
        this.deliveryGateway = deliveryGateway;
        this.clock = clock;
    }

    @Override
    public boolean deliver(UUID offerAttemptId, UUID expectedRideId,
                           UUID expectedMatchingRoundId, UUID expectedDriverId) {
        Instant now = clock.instant();
        RideOfferAttempt attempt = attemptRepository.claimPendingUndeliveredForDispatch(
                        offerAttemptId, now, now.minus(DISPATCH_RETRY_INTERVAL))
                .orElse(null);
        if (attempt == null) return false;
        if (!attempt.rideId().equals(expectedRideId)
                || !attempt.matchingRoundId().filter(expectedMatchingRoundId::equals).isPresent()
                || !attempt.driverId().equals(expectedDriverId)) {
            throw new IllegalArgumentException("RideOfferCreated event does not match the persisted offer attempt");
        }
        return dispatchClaimed(attempt);
    }

    /** Recovery path for offers whose event was consumed but whose device has not acknowledged delivery. */
    public int retryPendingUndelivered() {
        Instant now = clock.instant();
        List<RideOfferAttempt> claimed = attemptRepository.claimNextPendingUndeliveredForDispatch(
                now, now.minus(DISPATCH_RETRY_INTERVAL), RECOVERY_BATCH_SIZE);
        int sent = 0;
        for (RideOfferAttempt attempt : claimed) {
            try {
                if (dispatchClaimed(attempt)) sent++;
            } catch (RuntimeException failure) {
                // A single unavailable driver must not prevent other pending offers from being retried.
                // The durable dispatch timestamp makes this attempt eligible again after the retry interval.
                log.warn("Could not redispatch pending offer {}", attempt.id(), failure);
            }
        }
        return sent;
    }

    private boolean dispatchClaimed(RideOfferAttempt attempt) {
        if (attempt.status() != RideOfferStatus.PENDING || attempt.isDelivered()) return false;

        UUID matchingRoundId = attempt.matchingRoundId()
                .orElseThrow(() -> new IllegalStateException("New offer attempt has no matching round"));
        boolean roundOpen = matchingRoundRepository.findById(matchingRoundId)
                .map(round -> round.status() == MatchingRoundStatus.OPEN)
                .orElse(false);
        if (!roundOpen) {
            attemptRepository.save(attempt.cancel(clock.instant()));
            return false;
        }

        Ride ride = rideRepository.findById(attempt.rideId())
                .orElseThrow(() -> new IllegalStateException("Ride for offer attempt was not found"));
        if (ride.status() != RideStatus.MATCHING || ride.driverId() != null) {
            attemptRepository.save(attempt.cancel(clock.instant()));
            return false;
        }

        String principalName = recipientQuery.findEligiblePrincipal(attempt.driverId(), ride.category())
                .orElse(null);
        if (principalName == null) return false;

        var snapshot = attempt.routeSnapshot();
        DriverRideOfferMessage message = new DriverRideOfferMessage(
                attempt.id(),
                attempt.rideId(),
                ride.category(),
                ride.fareEstimate().fare().amount(),
                ride.fareEstimate().fare().currency().getCurrencyCode(),
                snapshot.pickup(),
                snapshot.destination(),
                snapshot.driverToPickup().distanceMeters(),
                snapshot.driverToPickup().durationSeconds(),
                snapshot.pickupToDestination().distanceMeters(),
                snapshot.pickupToDestination().durationSeconds(),
                attempt.createdAt()
        );
        return deliveryGateway.sendToDriver(principalName, message);
    }
}
