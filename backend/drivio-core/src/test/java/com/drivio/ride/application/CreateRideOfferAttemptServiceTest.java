package com.drivio.ride.application;

import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.CreateRideOfferAttemptService;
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
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.domain.event.IntegrationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CreateRideOfferAttemptServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private final RideRepository rides = mock(RideRepository.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final IntegrationEventPublisher events = mock(IntegrationEventPublisher.class);
    private final UUID driverId = UUID.randomUUID();
    private Ride ride;
    private MatchingRound round;

    @BeforeEach
    void setUp() {
        ride = Ride.request(UUID.randomUUID(), RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("20.00"), 10.0, "TEST"), NOW).beginMatching(NOW.plusSeconds(1));
        round = MatchingRound.start(ride.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), NOW.plusSeconds(1));
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(attempts.findPendingByRideId(ride.id())).thenReturn(Optional.empty());
        when(attempts.existsByMatchingRoundIdAndDriverId(round.id(), driverId)).thenReturn(false);
        when(attempts.save(any(RideOfferAttempt.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldPersistPendingAttemptAndOutboxEventWithoutStartingTtl() {
        RideOfferAttempt created = service().create(ride.id(), round.id(), snapshot());

        assertThat(created.status()).isEqualTo(com.drivio.ride.domain.model.RideOfferStatus.PENDING);
        assertThat(created.deliveredAt()).isNull();
        assertThat(created.expiresAt()).isNull();
        verify(attempts).save(any(RideOfferAttempt.class));

        ArgumentCaptor<IntegrationEvent> event = ArgumentCaptor.forClass(IntegrationEvent.class);
        verify(events).publish(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("RideOfferCreated");
        assertThat(event.getValue().aggregateType()).isEqualTo("RideOfferAttempt");
        assertThat(event.getValue().aggregateId()).isEqualTo(created.id());
        assertThat(event.getValue().payloadJson()).contains(created.id().toString(), driverId.toString());
    }

    @Test
    void shouldNotCreateAnotherAttemptWhenRideAlreadyHasPendingOffer() {
        when(attempts.findPendingByRideId(ride.id())).thenReturn(Optional.of(mock(RideOfferAttempt.class)));

        assertThatThrownBy(() -> service().create(ride.id(), round.id(), snapshot()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pending driver offer");
        verify(attempts, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void shouldNotCreateAttemptForDriverAlreadyOfferedInSameRound() {
        when(attempts.existsByMatchingRoundIdAndDriverId(round.id(), driverId)).thenReturn(true);

        assertThatThrownBy(() -> service().create(ride.id(), round.id(), snapshot()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already received");
        verify(attempts, never()).save(any());
        verifyNoInteractions(events);
    }

    private CreateRideOfferAttemptService service() {
        return new CreateRideOfferAttemptService(rides, rounds, attempts, events,
                Clock.fixed(NOW.plusSeconds(5), ZoneOffset.UTC));
    }

    private RideRouteSnapshot snapshot() {
        return new RideRouteSnapshot(driverId, new Coordinate(-23.54, -46.62),
                ride.route().origin(), ride.route().destination(),
                new RouteEstimate(1_000, 200, "approach"),
                new RouteEstimate(4_000, 800, "trip"), NOW.plusSeconds(3));
    }
}
