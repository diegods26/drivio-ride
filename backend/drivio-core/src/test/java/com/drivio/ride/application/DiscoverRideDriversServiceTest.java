package com.drivio.ride.application;

import com.drivio.ride.application.dto.DriverDiscoveryResult;
import com.drivio.ride.application.port.out.DriverCandidateEligibilityQuery;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.MatchingCandidateSnapshotRepository;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.DiscoverRideDriversService;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.infrastructure.config.MatchingDiscoveryProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DiscoverRideDriversServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T12:00:00Z");
    private final RideRepository rideRepository = mock(RideRepository.class);
    private final MatchingRoundRepository roundRepository = mock(MatchingRoundRepository.class);
    private final MatchingCandidateSnapshotRepository snapshots = mock(MatchingCandidateSnapshotRepository.class);
    private final RideOfferAttemptRepository attempts = mock(RideOfferAttemptRepository.class);
    private final RideMatchingStore redis = mock(RideMatchingStore.class);
    private final DriverCandidateEligibilityQuery eligibility = mock(DriverCandidateEligibilityQuery.class);
    private final MatchingDiscoveryProperties properties = new MatchingDiscoveryProperties();

    private UUID rideId;
    private UUID roundId;
    private final UUID nearest = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID third = UUID.randomUUID();
    private Ride ride;
    private MatchingRound round;

    @BeforeEach
    void setUp() {
        ride = Ride.request(UUID.randomUUID(), RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.65)),
                new FareEstimate(Money.brl("20.00"), 10.0, "TEST"), NOW).beginMatching(NOW.plusSeconds(1));
        rideId = ride.id();
        round = MatchingRound.start(rideId, 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.PREMIUM), NOW);
        roundId = round.id();
        when(roundRepository.findById(roundId)).thenReturn(Optional.of(round));
        when(snapshots.exists(roundId)).thenReturn(true);
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));
        when(attempts.findByMatchingRoundIdOrderByCreatedAt(round.id())).thenReturn(List.of());
    }

    @Test
    void shouldReturnEligibleDriversInSnapshotDistanceOrderAndUseRoundStrategy() {
        when(snapshots.findPage(roundId, 0, 101)).thenReturn(List.of(nearest, second, third));
        when(eligibility.findEligibleDriverIds(List.of(nearest, second, third), RideCategory.PREMIUM))
                .thenReturn(Set.of(second, nearest));

        DriverDiscoveryResult result = service().discover(rideId, roundId);

        assertThat(result.eligibleDriverIds()).containsExactly(nearest, second);
        assertThat(result.scannedCandidateCount()).isEqualTo(3);
        assertThat(result.scanOffset()).isZero();
        assertThat(result.moreNearbyCandidatesAvailable()).isFalse();
        verify(snapshots).findPage(roundId, 0, 101);
        verifyNoInteractions(redis);
        verify(eligibility).findEligibleDriverIds(List.of(nearest, second, third), RideCategory.PREMIUM);
    }

    @Test
    void shouldPersistEmptySnapshotWhenRedisHasNoNearbyDrivers() {
        when(snapshots.exists(roundId)).thenReturn(false);
        when(redis.findNearbyDriverIdsWithinRadius(-23.55, -46.63, 5.0)).thenReturn(List.of());
        when(snapshots.findPage(roundId, 0, 101)).thenReturn(List.of());

        assertThat(service().discover(rideId, roundId).eligibleDriverIds()).isEmpty();

        verify(snapshots).createIfAbsent(roundId, List.of());
        verifyNoInteractions(eligibility);
    }

    @Test
    void shouldNotReturnDriversAlreadyOfferedInThisRound() {
        when(snapshots.findPage(roundId, 0, 101)).thenReturn(List.of(nearest, second));
        when(eligibility.findEligibleDriverIds(List.of(nearest, second), RideCategory.PREMIUM))
                .thenReturn(Set.of(nearest, second));
        // The repository returns attempts from this round; only the driver ID is needed for exclusion.
        var attempt = mock(com.drivio.ride.domain.model.RideOfferAttempt.class);
        when(attempt.driverId()).thenReturn(second);
        when(attempts.findByMatchingRoundIdOrderByCreatedAt(round.id())).thenReturn(List.of(attempt));
        when(eligibility.findEligibleDriverIds(List.of(nearest), RideCategory.PREMIUM)).thenReturn(Set.of(nearest));

        assertThat(service().discover(rideId, roundId).eligibleDriverIds()).containsExactly(nearest);
        verify(eligibility).findEligibleDriverIds(List.of(nearest), RideCategory.PREMIUM);
    }

    @Test
    void shouldSignalWhenSnapshotHasMoreCandidatesThanTheConfiguredScanLimit() {
        properties.setScanLimit(2);
        when(snapshots.findPage(roundId, 0, 3)).thenReturn(List.of(nearest, second, third));
        when(eligibility.findEligibleDriverIds(List.of(nearest, second), RideCategory.PREMIUM))
                .thenReturn(Set.of(nearest, second));

        DriverDiscoveryResult result = service().discover(rideId, roundId);

        assertThat(result.eligibleDriverIds()).containsExactly(nearest, second);
        assertThat(result.scannedCandidateCount()).isEqualTo(2);
        assertThat(result.moreNearbyCandidatesAvailable()).isTrue();
        verify(eligibility).findEligibleDriverIds(List.of(nearest, second), RideCategory.PREMIUM);
    }

    @Test
    void shouldReadTheNextProximityPageFromThePersistedRoundOffset() {
        MatchingRound progressed = MatchingRound.restore(round.id(), round.rideId(), round.number(),
                round.strategy(), round.status(), round.createdAt(), null, 2);
        when(roundRepository.findById(roundId)).thenReturn(Optional.of(progressed));
        when(snapshots.findPage(roundId, 2, 101)).thenReturn(List.of(third, second));
        when(eligibility.findEligibleDriverIds(List.of(third, second), RideCategory.PREMIUM))
                .thenReturn(Set.of(third, second));

        DriverDiscoveryResult result = service().discover(rideId, roundId);

        assertThat(result.eligibleDriverIds()).containsExactly(third, second);
        assertThat(result.scanOffset()).isEqualTo(2);
        verify(snapshots).findPage(roundId, 2, 101);
        verifyNoInteractions(redis);
    }

    @Test
    void shouldCaptureRedisProximityOrderOnlyOnceForTheRound() {
        when(snapshots.exists(roundId)).thenReturn(false);
        when(redis.findNearbyDriverIdsWithinRadius(-23.55, -46.63, 5.0))
                .thenReturn(List.of(nearest, second, third));
        when(snapshots.findPage(roundId, 0, 101)).thenReturn(List.of(nearest, second, third));
        when(eligibility.findEligibleDriverIds(List.of(nearest, second, third), RideCategory.PREMIUM))
                .thenReturn(Set.of(nearest, second, third));

        DriverDiscoveryResult result = service().discover(rideId, roundId);

        assertThat(result.eligibleDriverIds()).containsExactly(nearest, second, third);
        verify(redis).findNearbyDriverIdsWithinRadius(-23.55, -46.63, 5.0);
        verify(snapshots).createIfAbsent(roundId, List.of(nearest, second, third));
    }

    @Test
    void shouldRejectRoundThatBelongsToAnotherRide() {
        assertThatThrownBy(() -> service().discover(UUID.randomUUID(), roundId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong");
        verifyNoInteractions(redis, eligibility);
    }

    @Test
    void shouldRejectNonMatchingRide() {
        Ride requested = Ride.request(UUID.randomUUID(), RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.65)),
                new FareEstimate(Money.brl("20.00"), 10.0, "TEST"), NOW);
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(requested));

        assertThatThrownBy(() -> service().discover(rideId, roundId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("being matched");
        verifyNoInteractions(redis, eligibility);
    }

    private DiscoverRideDriversService service() {
        return new DiscoverRideDriversService(rideRepository, roundRepository, snapshots, attempts,
                redis, eligibility, properties);
    }
}
