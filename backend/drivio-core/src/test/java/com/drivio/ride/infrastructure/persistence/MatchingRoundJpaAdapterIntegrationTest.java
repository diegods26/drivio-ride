package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.MatchingStrategyReason;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class MatchingRoundJpaAdapterIntegrationTest {

    @Autowired private MatchingRoundRepository matchingRoundRepository;
    @Autowired private RideRepository rideRepository;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void shouldPersistAndRestoreMatchingStrategyAndRoundState() {
        UUID rideId = createRide();
        Instant createdAt = Instant.parse("2026-12-09T12:00:00Z");
        MatchingStrategy strategy = new MatchingStrategy(RideCategory.PREMIUM,
                new BigDecimal("10.0"), new BigDecimal("30.00"),
                MatchingStrategyReason.SEARCH_RADIUS_EXPANSION);
        MatchingRound round = matchingRoundRepository.save(
                MatchingRound.start(rideId, 1, strategy, createdAt));
        entityManager.flush();
        entityManager.clear();

        MatchingRound restored = matchingRoundRepository.findById(round.id()).orElseThrow();
        assertThat(restored.rideId()).isEqualTo(rideId);
        assertThat(restored.number()).isEqualTo(1);
        assertThat(restored.strategy()).isEqualTo(strategy);
        assertThat(restored.status()).isEqualTo(MatchingRoundStatus.OPEN);
        assertThat(restored.completedAt()).isNull();
        assertThat(restored.candidateScanOffset()).isZero();
        assertThat(matchingRoundRepository.advanceCandidateScanOffset(round.id(), 0, 25)).isTrue();
        entityManager.flush();
        entityManager.clear();
        assertThat(matchingRoundRepository.findById(round.id()).orElseThrow().candidateScanOffset()).isEqualTo(25);
        assertThat(matchingRoundRepository.advanceCandidateScanOffset(round.id(), 0, 10)).isFalse();
        assertThat(matchingRoundRepository.findRecoverableOpenRoundsCreatedBefore(createdAt.plusSeconds(1), 10))
                .extracting(MatchingRound::id).contains(round.id());
        assertThat(matchingRoundRepository.findOpenByRideId(rideId)
                .map(MatchingRound::id)).contains(round.id());
    }

    @Test
    void shouldPersistRoundCompletionAndAllowTheNextRound() {
        UUID rideId = createRide();
        Instant createdAt = Instant.parse("2026-12-09T12:10:00Z");
        MatchingRound first = matchingRoundRepository.save(MatchingRound.start(rideId, 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        MatchingRound staleOpenSnapshot = first;

        MatchingRound exhausted = first.exhaust(createdAt.plusSeconds(20), 0);
        matchingRoundRepository.save(exhausted);
        MatchingRound second = matchingRoundRepository.save(MatchingRound.start(rideId, 2,
                MatchingStrategy.initial(RideCategory.COMFORT), createdAt.plusSeconds(21)));
        assertThatThrownBy(() -> matchingRoundRepository.save(staleOpenSnapshot))
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .hasMessageContaining("cannot be changed or reopened");
        entityManager.flush();
        entityManager.clear();

        assertThat(matchingRoundRepository.findByRideIdOrderByNumber(rideId))
                .extracting(MatchingRound::status)
                .containsExactly(MatchingRoundStatus.EXHAUSTED, MatchingRoundStatus.OPEN);
        assertThat(matchingRoundRepository.findOpenByRideId(rideId)
                .map(MatchingRound::id)).contains(second.id());
        assertThat(matchingRoundRepository.findById(first.id()).orElseThrow().completedAt())
                .isEqualTo(createdAt.plusSeconds(20));
    }

    @Test
    void shouldRejectMoreThanOneOpenRoundForTheSameRide() {
        UUID rideId = createRide();
        Instant createdAt = Instant.parse("2026-12-09T12:20:00Z");
        matchingRoundRepository.save(MatchingRound.start(rideId, 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        assertThatThrownBy(() -> matchingRoundRepository.save(MatchingRound.start(rideId, 2,
                MatchingStrategy.initial(RideCategory.COMFORT), createdAt.plusSeconds(1))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID createRide() {
        UUID passengerId = createUser(Role.PASSENGER);
        return rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("25.00"), 7.0, "TEST"),
                Instant.parse("2026-12-09T11:59:00Z"))).id();
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        userRepository.save(new UserJpaEntity(id, "Matching Test", "matching-" + id + "@example.com",
                role == Role.PASSENGER ? "41134746059" : "52998224725", "encoded-password", role,
                true, now, now));
        return id;
    }
}
