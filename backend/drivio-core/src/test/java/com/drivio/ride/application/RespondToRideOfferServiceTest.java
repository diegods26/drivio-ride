package com.drivio.ride.application;

import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferDecision;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RespondToRideOfferServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final RideRepository rides = mock(RideRepository.class);
    private final IntegrationEventPublisher events = mock(IntegrationEventPublisher.class);
    private final UUID driverId = UUID.randomUUID();
    private RideOfferAttempt delivered;
    private MatchingRound round;
    private Ride ride;
    private RespondToRideOfferService service;

    @BeforeEach
    void setUp() {
        UUID rideId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        ride = Ride.request(passengerId, RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("20.00"), 5.0, "TEST"), NOW.minusSeconds(5)).beginMatching(NOW.minusSeconds(4));
        // The offer and ride share the same durable aggregate identifier.
        ride = Ride.restore(rideId, passengerId, null, ride.status(), ride.category(), ride.route(),
                ride.fareEstimate(), null, null, ride.createdAt(), ride.updatedAt(), null, null, null, ride.version());
        when(rides.findById(rideId)).thenReturn(Optional.of(ride));
        UUID roundId = UUID.randomUUID();
        RideRouteSnapshot snapshot = new RideRouteSnapshot(driverId,
                new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65), new RouteEstimate(1_000, 200, "approach"),
                new RouteEstimate(4_000, 800, "trip"), NOW);
        delivered = RideOfferAttempt.create(roundId, rideId, snapshot, NOW)
                .markDelivered(NOW.plusSeconds(1));
        round = MatchingRound.start(rideId, 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), NOW);
        when(rounds.findById(roundId)).thenReturn(Optional.of(round));
        when(rounds.save(any(MatchingRound.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service = new RespondToRideOfferService(attempts, rounds, rides, events,
                Clock.fixed(NOW.plusSeconds(2), ZoneOffset.UTC));
    }

    @Test
    void shouldAtomicallyAcceptOfferAndAssignRide() {
        RideOfferAttempt accepted = delivered.accept(NOW.plusSeconds(2));
        when(attempts.findById(delivered.id())).thenReturn(Optional.of(delivered), Optional.of(accepted));
        when(attempts.acceptAndAssignRide(delivered.id(), driverId, NOW.plusSeconds(2))).thenReturn(true);

        var result = service.respond(delivered.id(), driverId, RideOfferDecision.ACCEPT);

        assertThat(result.status()).isEqualTo(RideOfferStatus.ACCEPTED);
        assertThat(result.idempotent()).isFalse();
        verify(attempts).acceptAndAssignRide(delivered.id(), driverId, NOW.plusSeconds(2));
        verify(rounds).save(argThat(saved -> saved.status() == com.drivio.ride.domain.model.MatchingRoundStatus.ACCEPTED));
        verify(events).publish(argThat(event -> event.eventType().equals("RideAccepted")
                && event.payloadJson().contains("passengerId")));
    }

    @Test
    void shouldRecordDeclineAndPublishContinuationEvent() {
        RideOfferAttempt declined = delivered.decline(NOW.plusSeconds(2));
        when(attempts.findById(delivered.id())).thenReturn(Optional.of(delivered), Optional.of(declined));
        when(attempts.declineIfPendingAndUnexpired(delivered.id(), driverId, NOW.plusSeconds(2)))
                .thenReturn(true);

        var result = service.respond(delivered.id(), driverId, RideOfferDecision.DECLINE);

        assertThat(result.status()).isEqualTo(RideOfferStatus.DECLINED);
        assertThat(result.idempotent()).isFalse();
        verify(events).publish(argThat(event -> event.eventType().equals("RideOfferResponseRecorded")
                && event.payloadJson().contains("DRIVER_DECLINED")));
        verify(rounds, never()).save(any());
    }

    @Test
    void shouldReturnSameResultForDuplicateDecline() {
        RideOfferAttempt declined = delivered.decline(NOW.plusSeconds(2));
        when(attempts.findById(delivered.id())).thenReturn(Optional.of(declined));

        var result = service.respond(delivered.id(), driverId, RideOfferDecision.DECLINE);

        assertThat(result.status()).isEqualTo(RideOfferStatus.DECLINED);
        assertThat(result.idempotent()).isTrue();
        verify(attempts, never()).declineIfPendingAndUnexpired(any(), any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void shouldRejectResponseAtOrAfterDeadline() {
        RespondToRideOfferService lateService = new RespondToRideOfferService(
                attempts, rounds, rides, events, Clock.fixed(delivered.expiresAt(), ZoneOffset.UTC));
        when(attempts.findById(delivered.id())).thenReturn(Optional.of(delivered));

        assertThatThrownBy(() -> lateService.respond(delivered.id(), driverId, RideOfferDecision.ACCEPT))
                .isInstanceOf(RideOfferAcknowledgementRejectedException.class)
                .hasMessageContaining("10-second");
        verify(attempts, never()).acceptAndAssignRide(any(), any(), any());
    }

    @Test
    void shouldRejectResponseFromAnotherDriver() {
        when(attempts.findById(delivered.id())).thenReturn(Optional.of(delivered));

        assertThatThrownBy(() -> service.respond(delivered.id(), UUID.randomUUID(), RideOfferDecision.ACCEPT))
                .isInstanceOf(RideOfferAcknowledgementRejectedException.class)
                .hasMessageContaining("another driver");
        verify(attempts, never()).acceptAndAssignRide(any(), any(), any());
        verify(attempts, never()).declineIfPendingAndUnexpired(any(), any(), any());
    }
}
