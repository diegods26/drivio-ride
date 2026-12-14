package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.usecase.DeliverRideOfferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recovers pending offers if the Kafka event was consumed while the driver was offline,
 * the socket disconnected during delivery, or the app did not acknowledge receipt.
 */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.ride-offers", name = "retry-enabled",
        havingValue = "true")
public class UndeliveredRideOfferRetryJob {

    private static final Logger log = LoggerFactory.getLogger(UndeliveredRideOfferRetryJob.class);

    private final DeliverRideOfferService deliverRideOfferService;

    public UndeliveredRideOfferRetryJob(DeliverRideOfferService deliverRideOfferService) {
        this.deliverRideOfferService = deliverRideOfferService;
    }

    @Scheduled(fixedDelayString = "${drivio.messaging.ride-offers.retry-poll-interval:PT1S}")
    public void retryPendingOffers() {
        int dispatched = deliverRideOfferService.retryPendingUndelivered();
        if (dispatched > 0) {
            log.debug("Redispatched {} pending driver offer(s)", dispatched);
        }
    }
}
