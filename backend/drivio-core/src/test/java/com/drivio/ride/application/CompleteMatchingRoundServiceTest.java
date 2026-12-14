package com.drivio.ride.application;

import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.CompleteMatchingRoundService;
import com.drivio.ride.domain.model.*;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.*;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CompleteMatchingRoundServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private final RideRepository rides = mock(RideRepository.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final IntegrationEventPublisher events = mock(IntegrationEventPublisher.class);
    private Ride ride;
    private MatchingRound round;
    private MatchingProcessingLease lease;
    private CompleteMatchingRoundService service;

    @BeforeEach
    void setUp() {
        ride = Ride.request(UUID.randomUUID(), RideCategory.PREMIUM,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("30.00"), 8.0, "TEST"), NOW.minusSeconds(20))
                .beginMatching(NOW.minusSeconds(10));
        round = MatchingRound.start(ride.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.PREMIUM), NOW.minusSeconds(10));
        lease = new MatchingProcessingLease(round.id(), UUID.randomUUID(), 1);
        when(rounds.assertProcessingLease(lease)).thenReturn(true);
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        when(rounds.findByRideIdOrderByNumber(ride.id())).thenReturn(List.of(round));
        when(rounds.save(any(MatchingRound.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(rides.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(attempts.findPendingByRideId(ride.id())).thenReturn(Optional.empty());
        when(attempts.findByMatchingRoundIdOrderByCreatedAt(round.id())).thenReturn(List.of());
        service = new CompleteMatchingRoundService(rides, rounds, attempts,
                new MatchingStrategyPolicy(), events, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldExpandPremiumSearchRadiusWhileLeaseIsValid() {
        service.completeIfExhausted(ride.id(), round.id(), false, lease);
        verify(rounds).assertProcessingLease(lease);
        verify(rounds).save(argThat(saved -> saved.status() == MatchingRoundStatus.EXHAUSTED));
        verify(rounds).save(argThat(saved -> saved.status() == MatchingRoundStatus.OPEN && saved.number() == 2
                && saved.strategy().searchRadiusKm().compareTo(new java.math.BigDecimal("10")) == 0));
        verify(events).publish(argThat(event -> event.eventType().equals("RideMatchingRoundStarted")));
    }

    @Test
    void shouldNotMutateRoundWhenLeaseWasFenced() {
        when(rounds.assertProcessingLease(lease)).thenReturn(false);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.completeIfExhausted(ride.id(), round.id(), false, lease));
        verify(rounds, never()).save(any(MatchingRound.class));
        verifyNoInteractions(events);
    }

    @Test
    void shouldNotExhaustRoundWhileRedisReportsMoreNearbyCandidates() {
        service.completeIfExhausted(ride.id(), round.id(), true, lease);
        verify(rounds, never()).save(any(MatchingRound.class));
        verify(rides, never()).save(any(Ride.class));
        verifyNoInteractions(events);
    }

    @Test
    void shouldEndStandardMatchingAndPublishPassengerCategorySuggestions() {
        Ride standardRide = Ride.request(UUID.randomUUID(), RideCategory.STANDARD,
                ride.route(), ride.fareEstimate(), NOW.minusSeconds(20)).beginMatching(NOW.minusSeconds(10));
        MatchingRound standardRound = MatchingRound.start(standardRide.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), NOW.minusSeconds(10));
        MatchingProcessingLease standardLease = new MatchingProcessingLease(standardRound.id(), UUID.randomUUID(), 1);
        when(rounds.assertProcessingLease(standardLease)).thenReturn(true);
        when(rounds.findById(standardRound.id())).thenReturn(Optional.of(standardRound));
        when(rides.findById(standardRide.id())).thenReturn(Optional.of(standardRide));
        when(rounds.findByRideIdOrderByNumber(standardRide.id())).thenReturn(List.of(standardRound));
        when(attempts.findPendingByRideId(standardRide.id())).thenReturn(Optional.empty());
        when(attempts.findByMatchingRoundIdOrderByCreatedAt(standardRound.id())).thenReturn(List.of());
        service.completeIfExhausted(standardRide.id(), standardRound.id(), false, standardLease);
        verify(rides).save(argThat(saved -> saved.status() == RideStatus.FAILED));
        verify(events).publish(argThat(event -> event.eventType().equals("RideMatchingExhausted")
                && event.payloadJson().contains("COMFORT") && event.payloadJson().contains("PREMIUM")));
    }
}
