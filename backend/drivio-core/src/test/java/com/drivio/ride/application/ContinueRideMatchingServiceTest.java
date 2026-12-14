package com.drivio.ride.application;

import com.drivio.ride.application.dto.PrepareRideOfferResult;
import com.drivio.ride.application.port.in.PrepareNextRideOfferUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.CompleteMatchingRoundService;
import com.drivio.ride.application.usecase.ContinueRideMatchingService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

class ContinueRideMatchingServiceTest {

    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final PrepareNextRideOfferUseCase prepare = mock(PrepareNextRideOfferUseCase.class);
    private final CompleteMatchingRoundService complete = mock(CompleteMatchingRoundService.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final UUID rideId = UUID.randomUUID();
    private final MatchingRound round = MatchingRound.start(rideId, 1,
            new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD),
            Instant.parse("2026-12-13T12:00:00Z"));
    private ContinueRideMatchingService service;

    @BeforeEach
    void setUp() {
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        when(attempts.findPendingByRideId(rideId)).thenReturn(Optional.empty());
        when(rounds.tryAcquireProcessingLease(any(), any(), any(), any())).thenReturn(true);
        service = new ContinueRideMatchingService(attempts, prepare, complete, rounds,
                Clock.fixed(Instant.parse("2026-12-13T12:00:00Z"), java.time.ZoneOffset.UTC));
    }

    @Test
    void shouldWaitWhenNextDriverOfferWasPrepared() {
        when(prepare.prepareNext(rideId, round.id())).thenReturn(
                new PrepareRideOfferResult(Optional.of(UUID.randomUUID()), 10, false));

        service.continueMatching(rideId, round.id());

        verify(prepare).prepareNext(rideId, round.id());
        verifyNoInteractions(complete);
    }

    @Test
    void shouldCompleteRoundWhenNoCandidateWasPreparedAndScanIsExhausted() {
        when(prepare.prepareNext(rideId, round.id())).thenReturn(
                new PrepareRideOfferResult(Optional.empty(), 10, false));

        service.continueMatching(rideId, round.id());

        verify(complete).completeIfExhausted(rideId, round.id(), false);
    }

    @Test
    void shouldSkipProcessingWhenAnotherInstanceOwnsTheLease() {
        when(rounds.tryAcquireProcessingLease(any(), any(), any(), any())).thenReturn(false);

        service.continueMatching(rideId, round.id());

        verifyNoInteractions(prepare, complete, attempts);
        verify(rounds, never()).releaseProcessingLease(any(), any());
    }

    @Test
    void shouldReleaseLeaseAfterProcessing() {
        when(prepare.prepareNext(rideId, round.id())).thenReturn(
                new PrepareRideOfferResult(Optional.of(UUID.randomUUID()), 1, false));

        service.continueMatching(rideId, round.id());

        verify(rounds).releaseProcessingLease(eq(round.id()), any());
    }

    @Test
    void shouldReleaseLeaseWhenProcessingFails() {
        when(prepare.prepareNext(rideId, round.id())).thenThrow(new IllegalStateException("temporary failure"));

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.continueMatching(rideId, round.id()));

        verify(rounds).releaseProcessingLease(eq(round.id()), any());
    }

    @Test
    void shouldIgnoreDuplicateEventForClosedRound() {
        MatchingRound closed = round.exhaust(round.createdAt().plusSeconds(1), 0);
        when(rounds.findById(round.id())).thenReturn(Optional.of(closed));

        service.continueMatching(rideId, round.id());

        verifyNoInteractions(prepare, complete);
    }
}
