
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import com.drivio.ride.infrastructure.config.RideOfferExpirationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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

    private final RideOfferAttemptRepository attemptRepository;
    private final RespondToRideOfferService responseService;
    private final RideOfferExpirationProperties properties;

    public ExpireRideOffersJob(
            RideOfferAttemptRepository attemptRepository,
            RespondToRideOfferService responseService,
            RideOfferExpirationProperties properties
    ) {
        this.attemptRepository = attemptRepository;
        this.responseService = responseService;
        this.properties = properties;
    }

    @Scheduled(
            fixedDelayString =
                    "${drivio.messaging.ride-offers.expiration-poll-interval:PT1S}"
    )
    public void expireDueOffers() {
        UUID claimToken = UUID.randomUUID();

        List<UUID> attemptIds =
                attemptRepository.claimDuePendingAttemptIds(
                        properties.getClaimLease(),
                        claimToken,
                        properties.getBatchSize()
                );

        for (UUID attemptId : attemptIds) {
            try {
                responseService.expire(attemptId, claimToken);
            } catch (RuntimeException failure) {
                scheduleRetry(attemptId, claimToken, failure);
            }
        }
    }

    private void scheduleRetry(
            UUID attemptId,
            UUID claimToken,
            RuntimeException failure
    ) {
        try {
            boolean scheduled =
                    attemptRepository.scheduleExpirationRetry(
                            attemptId,
                            properties.getFailureBackoff(),
                            claimToken
                    );

            if (scheduled) {
                log.warn(
                        "Could not expire ride offer attempt {}. Retry scheduled.",
                        attemptId,
                        failure
                );
            } else {
                log.debug(
                        "Expiration retry was not scheduled for attempt {}; " +
                                "its state or claim may have changed",
                        attemptId
                );
            }
        } catch (RuntimeException schedulingFailure) {
            schedulingFailure.addSuppressed(failure);

            log.error(
                    "Could not schedule expiration retry for attempt {}. " +
                            "Its expiration claim will remain until its lease expires.",
                    attemptId,
                    schedulingFailure
            );
        }
    }
}
