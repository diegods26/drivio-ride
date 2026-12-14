package com.drivio.ride.application;

import com.drivio.ride.application.dto.DriverRideOfferMessage;
import com.drivio.ride.application.port.out.DriverOfferRecipientQuery;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideOfferDeliveryGateway;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.DeliverRideOfferService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeliverRideOfferServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final RideRepository rides = mock(RideRepository.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final DriverOfferRecipientQuery recipients = mock(DriverOfferRecipientQuery.class);
    private final RideOfferDeliveryGateway gateway = mock(RideOfferDeliveryGateway.class);
    private final UUID driverId = UUID.randomUUID();
    private Ride ride;
    private MatchingRound round;
    private RideOfferAttempt attempt;
    private DeliverRideOfferService service;

    @BeforeEach
    void setUp() {
        ride = Ride.request(UUID.randomUUID(), RideCategory.COMFORT,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("32.50"), 8.0, "TEST"), NOW).beginMatching(NOW.plusSeconds(1));
        round = MatchingRound.start(ride.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.COMFORT), NOW.plusSeconds(1));
        RideRouteSnapshot snapshot = new RideRouteSnapshot(
                driverId, new Coordinate(-23.55, -46.63),
                ride.route().origin(), ride.route().destination(),
                new RouteEstimate(1_200, 240, "approach"),
                new RouteEstimate(4_500, 900, "trip"),
                NOW.plusSeconds(2));
        attempt = RideOfferAttempt.create(round.id(), ride.id(), snapshot, NOW.plusSeconds(2));
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        service = new DeliverRideOfferService(attempts, rides, rounds, recipients, gateway,
                Clock.fixed(NOW.plusSeconds(3), ZoneOffset.UTC));
    }

    @Test
    void shouldDeliverOfferOnlyToResolvedDriverPrincipal() {
        when(attempts.claimPendingUndeliveredForDispatch(
                attempt.id(), NOW.plusSeconds(3), NOW)).thenReturn(Optional.of(attempt));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(recipients.findEligiblePrincipal(driverId, RideCategory.COMFORT))
                .thenReturn(Optional.of("driver@example.com"));
        when(gateway.sendToDriver(eq("driver@example.com"), any(DriverRideOfferMessage.class)))
                .thenReturn(true);

        assertThat(service.deliver(attempt.id(), ride.id(), attempt.matchingRoundId().orElseThrow(), driverId)).isTrue();

        ArgumentCaptor<DriverRideOfferMessage> message = ArgumentCaptor.forClass(DriverRideOfferMessage.class);
        verify(gateway).sendToDriver(eq("driver@example.com"), message.capture());
        assertThat(message.getValue().offerAttemptId()).isEqualTo(attempt.id());
        assertThat(message.getValue().estimatedFare()).isEqualByComparingTo("32.50");
        assertThat(message.getValue().currency()).isEqualTo("BRL");
        assertThat(message.getValue().driverToPickupDistanceMeters()).isEqualTo(1_200);
    }

    @Test
    void shouldNotSendWhenNoEligiblePrincipalIsAvailable() {
        when(attempts.claimPendingUndeliveredForDispatch(
                attempt.id(), NOW.plusSeconds(3), NOW)).thenReturn(Optional.of(attempt));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(recipients.findEligiblePrincipal(driverId, RideCategory.COMFORT)).thenReturn(Optional.empty());

        assertThat(service.deliver(attempt.id(), ride.id(), attempt.matchingRoundId().orElseThrow(), driverId)).isFalse();
        verifyNoInteractions(gateway);
    }

    @Test
    void shouldNotSendWhenDispatchClaimWasAlreadyTaken() {
        when(attempts.claimPendingUndeliveredForDispatch(
                attempt.id(), NOW.plusSeconds(3), NOW)).thenReturn(Optional.empty());

        assertThat(service.deliver(attempt.id(), ride.id(), attempt.matchingRoundId().orElseThrow(), driverId)).isFalse();
        verifyNoInteractions(rides, recipients, gateway);
    }

    @Test
    void shouldRetryClaimedUndeliveredAttemptsInBoundedBatch() {
        when(attempts.claimNextPendingUndeliveredForDispatch(
                NOW.plusSeconds(3), NOW, 50)).thenReturn(List.of(attempt));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(recipients.findEligiblePrincipal(driverId, RideCategory.COMFORT))
                .thenReturn(Optional.of("driver@example.com"));
        when(gateway.sendToDriver(eq("driver@example.com"), any(DriverRideOfferMessage.class)))
                .thenReturn(true);

        assertThat(service.retryPendingUndelivered()).isEqualTo(1);
    }

    @Test
    void shouldContinueRetryBatchWhenOneDriverDeliveryFails() {
        UUID secondDriverId = UUID.randomUUID();
        RideRouteSnapshot secondSnapshot = new RideRouteSnapshot(
                secondDriverId, new Coordinate(-23.54, -46.62),
                ride.route().origin(), ride.route().destination(),
                new RouteEstimate(1_500, 300, "approach-2"),
                new RouteEstimate(4_500, 900, "trip-2"),
                NOW.plusSeconds(2));
        RideOfferAttempt secondAttempt = RideOfferAttempt.create(
                round.id(), ride.id(), secondSnapshot, NOW.plusSeconds(2));

        when(attempts.claimNextPendingUndeliveredForDispatch(
                NOW.plusSeconds(3), NOW, 50)).thenReturn(List.of(attempt, secondAttempt));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(recipients.findEligiblePrincipal(driverId, RideCategory.COMFORT))
                .thenReturn(Optional.of("failing-driver@example.com"));
        when(recipients.findEligiblePrincipal(secondDriverId, RideCategory.COMFORT))
                .thenReturn(Optional.of("healthy-driver@example.com"));
        when(gateway.sendToDriver(eq("failing-driver@example.com"), any(DriverRideOfferMessage.class)))
                .thenThrow(new IllegalStateException("temporary websocket failure"));
        when(gateway.sendToDriver(eq("healthy-driver@example.com"), any(DriverRideOfferMessage.class)))
                .thenReturn(true);

        assertThat(service.retryPendingUndelivered()).isEqualTo(1);

        verify(gateway).sendToDriver(eq("failing-driver@example.com"), any(DriverRideOfferMessage.class));
        verify(gateway).sendToDriver(eq("healthy-driver@example.com"), any(DriverRideOfferMessage.class));
    }
}
