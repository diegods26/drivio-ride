package com.drivio.ride.application;

import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.MatchRideService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.shared.application.port.out.IntegrationEventPublisher;
import com.drivio.shared.domain.event.IntegrationEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MatchRideServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-09T18:00:00Z");

    private final RideRepository rideRepository = mock(RideRepository.class);
    private final MatchingRoundRepository roundRepository = mock(MatchingRoundRepository.class);
    private final IntegrationEventPublisher eventPublisher = mock(IntegrationEventPublisher.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void shouldStartPremiumRoundAndPublishOutboxEventInSameApplicationFlow() {
        Ride requestedRide = rideRequest(RideCategory.PREMIUM);
        when(rideRepository.save(any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(roundRepository.findOpenByRideId(requestedRide.id())).thenReturn(Optional.empty());
        when(roundRepository.findByRideIdOrderByNumber(requestedRide.id())).thenReturn(List.of());
        when(roundRepository.save(any(MatchingRound.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchRideService service = service();
        Ride matchingRide = service.startMatching(requestedRide);

        assertThat(matchingRide.status()).isEqualTo(RideStatus.MATCHING);
        assertThat(matchingRide.category()).isEqualTo(RideCategory.PREMIUM);
        ArgumentCaptor<MatchingRound> roundCaptor = ArgumentCaptor.forClass(MatchingRound.class);
        verify(roundRepository).save(roundCaptor.capture());
        MatchingRound savedRound = roundCaptor.getValue();
        assertThat(savedRound.number()).isEqualTo(1);
        assertThat(savedRound.status()).isEqualTo(MatchingRoundStatus.OPEN);
        assertThat(savedRound.strategy().category()).isEqualTo(RideCategory.PREMIUM);
        assertThat(savedRound.strategy().searchRadiusKm()).isEqualByComparingTo("5");
        assertThat(savedRound.strategy().platformCommissionPercent()).isEqualByComparingTo("30");

        ArgumentCaptor<IntegrationEvent> eventCaptor = ArgumentCaptor.forClass(IntegrationEvent.class);
        verify(eventPublisher).publish(eventCaptor.capture());
        IntegrationEvent event = eventCaptor.getValue();
        assertThat(event.eventType()).isEqualTo("RideMatchingRoundStarted");
        assertThat(event.aggregateType()).isEqualTo("Ride");
        assertThat(event.aggregateId()).isEqualTo(requestedRide.id());
        assertThat(event.correlationId()).isEqualTo(requestedRide.id());
        assertThat(event.payloadJson())
                .contains("\"category\":\"PREMIUM\"")
                .contains("\"searchRadiusKm\":5")
                .contains("\"platformCommissionPercent\":30");
    }

    @Test
    void shouldNotCreateDuplicateRoundOrOutboxEventWhenAnOpenRoundAlreadyExists() {
        Ride matchingRide = rideRequest(RideCategory.COMFORT).beginMatching(NOW);
        MatchingRound existingRound = MatchingRound.start(
                matchingRide.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.COMFORT), NOW
        );
        when(roundRepository.findOpenByRideId(matchingRide.id())).thenReturn(Optional.of(existingRound));

        Ride result = service().startMatching(matchingRide);

        assertThat(result).isSameAs(matchingRide);
        verify(roundRepository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
        verifyNoInteractions(rideRepository);
    }

    @Test
    void shouldNotRestartInitialStrategyWhenMatchingHistoryAlreadyExists() {
        Ride matchingRide = rideRequest(RideCategory.STANDARD).beginMatching(NOW);
        MatchingRound previousRound = MatchingRound.start(
                matchingRide.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), NOW.minusSeconds(60)
        ).exhaust(NOW.minusSeconds(30), 0);
        when(roundRepository.findOpenByRideId(matchingRide.id())).thenReturn(Optional.empty());
        when(roundRepository.findByRideIdOrderByNumber(matchingRide.id())).thenReturn(List.of(previousRound));

        assertThatThrownBy(() -> service().startMatching(matchingRide))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("matching strategy workflow");
        verify(roundRepository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void shouldRejectRideOutsideRequestingOrMatchingState() {
        Ride requested = rideRequest(RideCategory.STANDARD);
        Ride cancelledRide = requested.cancelByPassenger(requested.passengerId(), "cancelled", NOW);

        assertThatThrownBy(() -> service().startMatching(cancelledRide))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("requested or matching");
        verifyNoInteractions(roundRepository, eventPublisher, rideRepository);
    }

    private MatchRideService service() {
        return new MatchRideService(rideRepository, roundRepository,
                new MatchingStrategyPolicy(), eventPublisher, clock);
    }

    private Ride rideRequest(RideCategory category) {
        UUID passengerId = UUID.randomUUID();
        RideRoute route = new RideRoute(
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5629, -46.6544)
        );
        return Ride.request(passengerId, category, route,
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE"), NOW.minusSeconds(10));
    }
}
