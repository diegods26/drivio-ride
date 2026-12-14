package com.drivio.ride.application.usecase;

import com.drivio.ride.application.port.in.StartRideMatchingUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.domain.event.IntegrationEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Starts a durable matching round and records its asynchronous work in the transactional outbox. */
@Service
public class MatchRideService implements StartRideMatchingUseCase {

    private final RideRepository rideRepository;
    private final MatchingRoundRepository matchingRoundRepository;
    private final MatchingStrategyPolicy matchingStrategyPolicy;
    private final IntegrationEventPublisher eventPublisher;
    private final Clock clock;

    public MatchRideService(
            RideRepository rideRepository,
            MatchingRoundRepository matchingRoundRepository,
            MatchingStrategyPolicy matchingStrategyPolicy,
            IntegrationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.rideRepository = rideRepository;
        this.matchingRoundRepository = matchingRoundRepository;
        this.matchingStrategyPolicy = matchingStrategyPolicy;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Starts the first matching round. Candidate discovery and offer delivery are asynchronous
     * consumers of RideMatchingRoundStarted; they are deliberately not performed in this transaction.
     */
    @Override
    @Transactional
    public Ride startMatching(Ride requestedRide) {
        if (requestedRide.status() == RideStatus.REQUESTED) {
            requestedRide = rideRepository.save(requestedRide.beginMatching(clock.instant()));
        } else if (requestedRide.status() != RideStatus.MATCHING) {
            throw new IllegalStateException("Only a requested or matching ride can start matching");
        }

        if (matchingRoundRepository.findOpenByRideId(requestedRide.id()).isPresent()) {
            return requestedRide;
        }

        List<MatchingRound> previousRounds = matchingRoundRepository
                .findByRideIdOrderByNumber(requestedRide.id());
        if (!previousRounds.isEmpty()) {
            throw new IllegalStateException(
                    "A ride with matching history must continue through the matching strategy workflow"
            );
        }

        Instant now = clock.instant();
        MatchingStrategy strategy = matchingStrategyPolicy.initialStrategy(requestedRide.category());
        MatchingRound round = matchingRoundRepository.save(
                MatchingRound.start(requestedRide.id(), 1, strategy, now)
        );

        eventPublisher.publish(new IntegrationEvent(
                UUID.randomUUID(),
                "RideMatchingRoundStarted",
                1,
                "Ride",
                requestedRide.id(),
                now,
                toPayload(requestedRide.id(), round),
                requestedRide.id(),
                null
        ));

        return requestedRide;
    }

    private static String toPayload(UUID rideId, MatchingRound round) {
        MatchingStrategy strategy = round.strategy();
        return "{"
                + "\"rideId\":\"" + rideId + "\","
                + "\"matchingRoundId\":\"" + round.id() + "\","
                + "\"roundNumber\":" + round.number() + ","
                + "\"category\":\"" + strategy.category().name() + "\","
                + "\"searchRadiusKm\":" + strategy.searchRadiusKm().toPlainString() + ","
                + "\"platformCommissionPercent\":" + strategy.platformCommissionPercent().toPlainString() + ","
                + "\"reason\":\"" + strategy.reason().name() + "\""
                + "}";
    }
}
