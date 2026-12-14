package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;

class MatchingRecoveryJobTest {

    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final ContinueRideMatchingUseCase continuation = mock(ContinueRideMatchingUseCase.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-13T12:00:10Z"), ZoneOffset.UTC);

    @Test
    void shouldRecoverOldOpenRoundsInBatch() {
        UUID rideId = UUID.randomUUID();
        MatchingRound round = MatchingRound.start(rideId, 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD),
                Instant.parse("2026-12-13T12:00:00Z"));
        when(rounds.findRecoverableOpenRoundsCreatedBefore(Instant.parse("2026-12-13T12:00:08Z"), 50))
                .thenReturn(List.of(round));

        new MatchingRecoveryJob(rounds, continuation, clock).recoverOpenRounds();

        verify(continuation).continueMatching(rideId, round.id());
    }

    @Test
    void shouldContinueRecoveringOtherRoundsWhenOneRoundFails() {
        UUID firstRideId = UUID.randomUUID();
        UUID secondRideId = UUID.randomUUID();
        MatchingRound first = MatchingRound.start(firstRideId, 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD),
                Instant.parse("2026-12-13T12:00:00Z"));
        MatchingRound second = MatchingRound.start(secondRideId, 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.COMFORT),
                Instant.parse("2026-12-13T12:00:01Z"));
        when(rounds.findRecoverableOpenRoundsCreatedBefore(Instant.parse("2026-12-13T12:00:08Z"), 50))
                .thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("temporary matching failure"))
                .when(continuation).continueMatching(firstRideId, first.id());

        new MatchingRecoveryJob(rounds, continuation, clock).recoverOpenRounds();

        verify(continuation).continueMatching(firstRideId, first.id());
        verify(continuation).continueMatching(secondRideId, second.id());
    }
}
