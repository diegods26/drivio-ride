
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        prefix = "drivio.messaging.ride-offers",
        name = "expiration-enabled",
        havingValue = "true"
)
public class ExpireRideOffersJob {

    private static final Logger log =
            LoggerFactory.getLogger(ExpireRideOffersJob.class);

    private static final int BATCH_SIZE = 100;
    private static final Duration FAILURE_BACKOFF = Duration.ofSeconds(5);

    private final RideOfferAttemptRepository attemptRepository;
    private final RespondToRideOfferService responseService;
    private final Clock clock;

    public ExpireRideOffersJob(
            RideOfferAttemptRepository attemptRepository,
            RespondToRideOfferService responseService,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.responseService = responseService;
        this.clock = clock;
    }

    @Scheduled(
            fixedDelayString =
                    "${drivio.messaging.ride-offers.expiration-poll-interval:PT1S}"
    )
    public void expireDueOffers() {
        Instant now = clock.instant();

        List<UUID> due = attemptRepository.findDuePendingAttemptIds(
                now,
                BATCH_SIZE
        );

        for (UUID attemptId : due) {
            try {
                responseService.expire(attemptId);
            } catch (RuntimeException failure) {
                scheduleRetry(attemptId, failure);
            }
        }
    }

    private void scheduleRetry(UUID attemptId, RuntimeException failure) {
        Instant retryAt = clock.instant().plus(FAILURE_BACKOFF);

        try {
            boolean scheduled = attemptRepository.scheduleExpirationRetry(
                    attemptId,
                    clock.instant(),
                    retryAt
            );

            if (scheduled) {
                log.warn(
                        "Could not expire ride offer attempt {}. Retry scheduled at {}",
                        attemptId,
                        retryAt,
                        failure
                );
            } else {
                log.debug(
                        "Expiration retry was not scheduled for attempt {}; " +
                                "its state or retry deadline may have changed",
                        attemptId
                );
            }
        } catch (RuntimeException schedulingFailure) {
            schedulingFailure.addSuppressed(failure);

            log.error(
                    "Could not schedule expiration retry for attempt {}. " +
                            "The attempt may be selected again immediately.",
                    attemptId,
                    schedulingFailure
            );
        }
    }
}
