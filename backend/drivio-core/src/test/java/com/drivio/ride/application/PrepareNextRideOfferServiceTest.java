package com.drivio.ride.application;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.ride.application.dto.DriverDiscoveryResult;
import com.drivio.ride.application.port.in.DiscoverRideDriversUseCase;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideLocationReader;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.port.out.RouteProvider;
import com.drivio.ride.application.usecase.CreateRideOfferAttemptService;
import com.drivio.ride.application.usecase.PrepareNextRideOfferService;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PrepareNextRideOfferServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private final DiscoverRideDriversUseCase discovery = mock(DiscoverRideDriversUseCase.class);
    private final RideRepository rides = mock(RideRepository.class);
    private final MatchingRoundRepository rounds = mock(MatchingRoundRepository.class);
    private final RideLocationReader locations = mock(RideLocationReader.class);
    private final RouteProvider routes = mock(RouteProvider.class);
    private final CreateRideOfferAttemptService createAttempt = mock(CreateRideOfferAttemptService.class);
    private final UUID firstDriver = UUID.randomUUID();
    private final UUID secondDriver = UUID.randomUUID();
    private Ride ride;
    private MatchingRound round;

    @BeforeEach
    void setUp() {
        ride = Ride.request(UUID.randomUUID(), RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("20.00"), 10.0, "TEST"), NOW).beginMatching(NOW.plusSeconds(1));
        round = MatchingRound.start(ride.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), NOW.plusSeconds(1));
        when(discovery.discover(ride.id(), round.id()))
                .thenReturn(new DriverDiscoveryResult(List.of(firstDriver, secondDriver), 2, false));
        when(rides.findById(ride.id())).thenReturn(Optional.of(ride));
        when(rounds.findById(round.id())).thenReturn(Optional.of(round));
        when(rounds.advanceCandidateScanOffset(round.id(), 0, 2)).thenReturn(true);
        when(rounds.advanceCandidateScanOffset(round.id(), 0, 100)).thenReturn(true);
        when(locations.findByDriverId(firstDriver)).thenReturn(Optional.empty());
        when(locations.findByDriverId(secondDriver)).thenReturn(Optional.of(new DriverLocationUpdate(
                secondDriver, -23.54, -46.62, 0.0, 0.0, NOW)));
        when(routes.estimateRoute(any(), any())).thenReturn(new RouteEstimate(1_000, 200, "geometry"));
        RideOfferAttempt createdAttempt = mock(RideOfferAttempt.class);
        when(createdAttempt.id()).thenReturn(UUID.randomUUID());
        when(createAttempt.create(eq(ride.id()), eq(round.id()), any(RideRouteSnapshot.class)))
                .thenReturn(createdAttempt);
    }

    @Test
    void shouldSkipDriverWithoutLocationAndPrepareOfferForNextEligibleDriver() {
        var result = service().prepareNext(ride.id(), round.id());

        assertThat(result.scannedCandidateCount()).isEqualTo(2);
        assertThat(result.moreNearbyCandidatesAvailable()).isFalse();
        assertThat(result.offerAttemptId()).isPresent();
        verify(locations).findByDriverId(firstDriver);
        verify(locations).findByDriverId(secondDriver);
        verify(routes, times(2)).estimateRoute(any(), any());
        verify(createAttempt).create(eq(ride.id()), eq(round.id()), any(RideRouteSnapshot.class));
        verify(rounds).advanceCandidateScanOffset(round.id(), 0, 2);
    }

    @Test
    void shouldPreservePartialScanSignalWhenNoCandidateCanBePrepared() {
        when(discovery.discover(ride.id(), round.id()))
                .thenReturn(new DriverDiscoveryResult(List.of(firstDriver), 100, true));

        var result = service().prepareNext(ride.id(), round.id());

        assertThat(result.offerAttemptId()).isEmpty();
        assertThat(result.moreNearbyCandidatesAvailable()).isTrue();
        verifyNoInteractions(routes, createAttempt);
        verify(rounds).advanceCandidateScanOffset(round.id(), 0, 100);
    }

    private PrepareNextRideOfferService service() {
        return new PrepareNextRideOfferService(discovery, rides, rounds, locations, routes, createAttempt,
                Clock.fixed(NOW.plusSeconds(3), ZoneOffset.UTC));
    }
}
