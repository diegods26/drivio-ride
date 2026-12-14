package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** Re-drives durable open rounds after Kafka redelivery, process restarts, or transient failures. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.matching", name = "recovery-enabled",
        havingValue = "true")
public class MatchingRecoveryJob {

    private static final Logger log = LoggerFactory.getLogger(MatchingRecoveryJob.class);
    private static final int BATCH_SIZE = 50;
    private static final Duration MINIMUM_ROUND_AGE = Duration.ofSeconds(2);

    private final MatchingRoundRepository rounds;
    private final ContinueRideMatchingUseCase continueMatching;
    private final Clock clock;

    public MatchingRecoveryJob(MatchingRoundRepository rounds,
                              ContinueRideMatchingUseCase continueMatching,
                              Clock clock) {
        this.rounds = rounds;
        this.continueMatching = continueMatching;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${drivio.messaging.matching.recovery-poll-interval:PT3S}")
    public void recoverOpenRounds() {
        var candidates = rounds.findRecoverableOpenRoundsCreatedBefore(clock.instant().minus(MINIMUM_ROUND_AGE), BATCH_SIZE);
        for (var round : candidates) {
            try {
                continueMatching.continueMatching(round.rideId(), round.id());
            } catch (RuntimeException failure) {
                log.warn("Could not recover matching round {} for ride {}", round.id(), round.rideId(), failure);
            }
        }
    }
}
