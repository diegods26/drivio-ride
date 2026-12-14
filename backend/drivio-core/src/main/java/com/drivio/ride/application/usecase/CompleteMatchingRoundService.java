package com.drivio.ride.application.usecase;

import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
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
import java.util.stream.Collectors;

/** Closes an exhausted round and atomically creates the next strategy round or ends matching. */
@Service
public class CompleteMatchingRoundService {

    private final RideRepository rideRepository;
    private final MatchingRoundRepository roundRepository;
    private final RideOfferAttemptRepository attemptRepository;
    private final MatchingStrategyPolicy strategyPolicy;
    private final IntegrationEventPublisher eventPublisher;
    private final Clock clock;

    public CompleteMatchingRoundService(
            RideRepository rideRepository,
            MatchingRoundRepository roundRepository,
            RideOfferAttemptRepository attemptRepository,
            MatchingStrategyPolicy strategyPolicy,
            IntegrationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.rideRepository = rideRepository;
        this.roundRepository = roundRepository;
        this.attemptRepository = attemptRepository;
        this.strategyPolicy = strategyPolicy;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public void completeIfExhausted(UUID rideId, UUID matchingRoundId, boolean moreNearbyCandidatesAvailable) {
        MatchingRound round = roundRepository.findById(matchingRoundId).orElse(null);
        if (round == null || !round.rideId().equals(rideId)
                || round.status() != MatchingRoundStatus.OPEN) return;

        Ride ride = rideRepository.findById(rideId).orElse(null);
        if (ride == null || ride.status() != RideStatus.MATCHING || ride.driverId() != null) return;

        if (attemptRepository.findPendingByRideId(rideId).isPresent()) return;
        List<RideOfferAttempt> attempts = attemptRepository.findByMatchingRoundIdOrderByCreatedAt(matchingRoundId);
        if (attempts.stream().anyMatch(a -> a.status() == RideOfferStatus.PENDING)) return;
        // Never declare a radius exhausted while Redis reports additional candidates beyond
        // the configured scan window. A later paginated discovery step must inspect those first.
        if (moreNearbyCandidatesAvailable) return;

        boolean allOfferedDriversRejected = !attempts.isEmpty() && attempts.stream().allMatch(a ->
                a.status() == RideOfferStatus.DECLINED || a.status() == RideOfferStatus.EXPIRED);
        MatchingStrategy nextStrategy = null;
        if (allOfferedDriversRejected) {
            nextStrategy = strategyPolicy.afterAllCandidatesRejected(round.strategy()).orElse(null);
        } else {
            nextStrategy = strategyPolicy.afterNoEligibleDrivers(round.strategy()).orElse(null);
        }

        Instant now = clock.instant();
        roundRepository.save(round.exhaust(now, 0));
        if (nextStrategy != null) {
            List<MatchingRound> history = roundRepository.findByRideIdOrderByNumber(rideId);
            int nextNumber = history.stream().mapToInt(MatchingRound::number).max().orElse(round.number()) + 1;
            MatchingRound nextRound = roundRepository.save(MatchingRound.start(rideId, nextNumber, nextStrategy, now));
            publishRoundStarted(ride, nextRound, now);
            return;
        }

        // No category switch is automatic. The passenger receives the allowed alternatives and
        // must explicitly request a new category; the unmatched ride is closed as FAILED.
        rideRepository.save(ride.fail(now));
        String alternatives = strategyPolicy.suggestedAlternatives(ride.category()).stream()
                .map(Enum::name).collect(Collectors.joining("\",\"", "\"", "\""));
        String payload = "{\"rideId\":\"" + rideId + "\",\"suggestedCategories\":[" + alternatives + "]}";
        eventPublisher.publish(new IntegrationEvent(
                UUID.randomUUID(), "RideMatchingExhausted", 1, "Ride", rideId,
                now, payload, rideId, null));
    }

    private void publishRoundStarted(Ride ride, MatchingRound round, Instant now) {
        MatchingStrategy strategy = round.strategy();
        String payload = "{"
                + "\"rideId\":\"" + ride.id() + "\","
                + "\"matchingRoundId\":\"" + round.id() + "\","
                + "\"roundNumber\":" + round.number() + ","
                + "\"category\":\"" + strategy.category().name() + "\","
                + "\"searchRadiusKm\":" + strategy.searchRadiusKm().toPlainString() + ","
                + "\"platformCommissionPercent\":" + strategy.platformCommissionPercent().toPlainString() + ","
                + "\"reason\":\"" + strategy.reason().name() + "\""
                + "}";
        eventPublisher.publish(new IntegrationEvent(
                UUID.randomUUID(), "RideMatchingRoundStarted", 1,
                "Ride", ride.id(), now, payload, ride.id(), null));
    }
}
