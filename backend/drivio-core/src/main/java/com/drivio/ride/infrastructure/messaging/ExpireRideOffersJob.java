package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Expires due delivered offers in small batches; each state transition is independently atomic. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.ride-offers", name = "expiration-enabled",
        havingValue = "true")
public class ExpireRideOffersJob {

    private static final Logger log = LoggerFactory.getLogger(ExpireRideOffersJob.class);
    private static final int BATCH_SIZE = 100;

    private final RideOfferAttemptRepository attemptRepository;
    private final RespondToRideOfferService responseService;
    private final Clock clock;

    public ExpireRideOffersJob(RideOfferAttemptRepository attemptRepository,
                               RespondToRideOfferService responseService,
                               Clock clock) {
        this.attemptRepository = attemptRepository;
        this.responseService = responseService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${drivio.messaging.ride-offers.expiration-poll-interval:PT1S}")
    public void expireDueOffers() {
        List<UUID> due = attemptRepository.findDuePendingAttemptIds(clock.instant(), BATCH_SIZE);
        for (UUID attemptId : due) {
            try {
                responseService.expire(attemptId);
            } catch (RuntimeException failure) {
                log.warn("Could not expire ride offer attempt {}", attemptId, failure);
            }
        }
    }
}
