
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import com.drivio.ride.infrastructure.config.RideOfferExpirationProperties;
import com.drivio.ride.infrastructure.metrics.RideOfferExpirationMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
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
    private final RideOfferExpirationMetrics metrics;

    public ExpireRideOffersJob(
            RideOfferAttemptRepository attemptRepository,
            RespondToRideOfferService responseService,
            RideOfferExpirationProperties properties,
            MeterRegistry meterRegistry
    ) {
        this.attemptRepository = attemptRepository;
        this.responseService = responseService;
        this.properties = properties;
        this.metrics = new RideOfferExpirationMetrics(meterRegistry);
    }

    @Scheduled(
            fixedDelayString =
                    "${drivio.messaging.ride-offers.expiration-poll-interval:PT1S}"
    )
    public void expireDueOffers() {
        Timer.Sample batchSample = metrics.startBatch();

        try {
            UUID claimToken = UUID.randomUUID();

            List<UUID> attemptIds =
                    attemptRepository.claimDuePendingAttemptIds(
                            properties.getClaimLease(),
                            claimToken,
                            properties.getBatchSize()
                    );

            metrics.recordClaimed(attemptIds.size());

            for (UUID attemptId : attemptIds) {
                try {
                    boolean expired =
                            responseService.expire(attemptId, claimToken);

                    if (expired) {
                        metrics.recordExpired();
                    } else {
                        metrics.recordNotApplied();
                    }
                } catch (RuntimeException failure) {
                    metrics.recordFailure();
                    scheduleRetry(attemptId, claimToken, failure);
                }
            }
        } finally {
            metrics.stopBatch(batchSample);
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
                metrics.recordRetryScheduled();

                log.warn(
                        "Could not expire ride offer attempt {}. Retry scheduled.",
                        attemptId,
                        failure
                );
            } else {
                metrics.recordRetryNotScheduled();

                log.debug(
                        "Expiration retry was not scheduled for attempt {}; " +
                                "its state or claim may have changed",
                        attemptId
                );
            }
        } catch (RuntimeException schedulingFailure) {
            metrics.recordRetryFailed();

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
