package com.drivio.ride.application;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.dto.PrepareRideOfferResult;
import com.drivio.ride.application.port.in.PrepareNextRideOfferUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.CompleteMatchingRoundService;
import com.drivio.ride.application.usecase.ContinueRideMatchingService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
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
    private final MatchingProcessingLease lease = new MatchingProcessingLease(round.id(), UUID.randomUUID(), 1);
    private ContinueRideMatchingService service;

    @BeforeEach
    void setUp() {
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        when(attempts.findPendingByRideId(rideId)).thenReturn(Optional.empty());
        when(rounds.tryAcquireProcessingLease(eq(round.id()), any(), any())).thenReturn(Optional.of(lease));
        service = new ContinueRideMatchingService(attempts, prepare, complete, rounds);
    }

    @Test
    void shouldWaitWhenNextDriverOfferWasPrepared() {
        when(prepare.prepareNext(rideId, round.id(), lease)).thenReturn(
                new PrepareRideOfferResult(Optional.of(UUID.randomUUID()), 10, false));
        service.continueMatching(rideId, round.id());
        verify(prepare).prepareNext(rideId, round.id(), lease);
        verifyNoInteractions(complete);
    }

    @Test
    void shouldCompleteRoundWhenNoCandidateWasPreparedAndScanIsExhausted() {
        when(prepare.prepareNext(rideId, round.id(), lease)).thenReturn(
                new PrepareRideOfferResult(Optional.empty(), 10, false));
        service.continueMatching(rideId, round.id());
        verify(complete).completeIfExhausted(rideId, round.id(), false, lease);
    }

    @Test
    void shouldSkipProcessingWhenAnotherInstanceOwnsTheLease() {
        when(rounds.tryAcquireProcessingLease(eq(round.id()), any(), any())).thenReturn(Optional.empty());
        service.continueMatching(rideId, round.id());
        verifyNoInteractions(prepare, complete, attempts);
        verify(rounds, never()).releaseProcessingLease(any());
    }

    @Test
    void shouldReleaseLeaseAfterProcessing() {
        when(prepare.prepareNext(rideId, round.id(), lease)).thenReturn(
                new PrepareRideOfferResult(Optional.of(UUID.randomUUID()), 1, false));
        service.continueMatching(rideId, round.id());
        verify(rounds).releaseProcessingLease(lease);
    }

    @Test
    void shouldReleaseLeaseWhenProcessingFails() {
        when(prepare.prepareNext(rideId, round.id(), lease)).thenThrow(new IllegalStateException("temporary failure"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.continueMatching(rideId, round.id()));
        verify(rounds).releaseProcessingLease(lease);
    }
}
