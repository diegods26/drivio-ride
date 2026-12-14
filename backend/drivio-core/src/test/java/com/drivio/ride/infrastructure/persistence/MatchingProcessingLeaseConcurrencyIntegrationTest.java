package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.dto.MatchingProcessingLease;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** Uses independent worker threads/transactions against the configured PostgreSQL test database. */
@SpringBootTest
class MatchingProcessingLeaseConcurrencyIntegrationTest {
    @Autowired private MatchingRoundRepository rounds;
    @Autowired private RideRepository rides;
    @Autowired private UserJpaRepository users;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void concurrentWorkersMustNotAcquireTheSameOpenRound() throws Exception {
        UUID roundId = createOpenRound();
        var pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> acquireAfterBarrier(roundId, ready, start));
            var second = pool.submit(() -> acquireAfterBarrier(roundId, ready, start));
            ready.await();
            start.countDown();
            List<OptionalValue> outcomes = List.of(first.get(), second.get());
            assertThat(outcomes.stream().filter(OptionalValue::isPresent).count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void expiredLeaseMustBeReacquiredWithHigherTokenAndFenceTheOldOwner() {
        UUID roundId = createOpenRound();
        MatchingProcessingLease oldLease = rounds.tryAcquireProcessingLease(
                roundId, UUID.randomUUID(), Duration.ofMinutes(1)).orElseThrow();
        jdbc.update("UPDATE matching_rounds SET processing_lease_until = clock_timestamp() - INTERVAL '1 second' WHERE id = ?", roundId);

        MatchingProcessingLease newLease = rounds.tryAcquireProcessingLease(
                roundId, UUID.randomUUID(), Duration.ofMinutes(1)).orElseThrow();

        assertThat(newLease.fencingToken()).isGreaterThan(oldLease.fencingToken());
        assertThat(rounds.assertProcessingLease(oldLease)).isFalse();
        assertThat(rounds.advanceCandidateScanOffset(oldLease, 0, 1)).isFalse();
        assertThat(rounds.renewProcessingLease(oldLease, Duration.ofMinutes(1))).isFalse();
        assertThat(rounds.releaseProcessingLease(oldLease)).isFalse();
        assertThat(rounds.renewProcessingLease(newLease, Duration.ofMinutes(1))).isTrue();
        assertThat(rounds.releaseProcessingLease(newLease)).isTrue();
    }

    private OptionalValue acquireAfterBarrier(UUID roundId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        return new OptionalValue(rounds.tryAcquireProcessingLease(roundId, UUID.randomUUID(), Duration.ofMinutes(2)).orElse(null));
    }

    private UUID createOpenRound() {
        UUID passengerId = UUID.randomUUID();
        Instant now = Instant.now();
        users.save(new UserJpaEntity(passengerId, "Lease Integration", "lease-" + passengerId + "@example.com",
                validCpf(passengerId), "encoded-password", Role.PASSENGER, true, now, now));
        Ride ride = rides.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("25.00"), 7.0, "TEST"), now));
        return rounds.save(MatchingRound.start(ride.id(), 1,
                new MatchingStrategyPolicy().initialStrategy(RideCategory.STANDARD), now)).id();
    }

    private static String validCpf(UUID seed) {
        long value = Math.floorMod(seed.getMostSignificantBits(), 1_000_000_000L);
        String digits = String.format("%09d", value);

        int firstSum = 0;

        for (int i = 0; i < 9; i++) {
            firstSum += (digits.charAt(i) - '0') * (10 - i);
        }

        int firstRemainder = firstSum % 11;
        int firstDigit = firstRemainder < 2 ? 0 : 11 - firstRemainder;

        int secondSum = 0;

        for (int i = 0; i < 9; i++) {
            secondSum += (digits.charAt(i) - '0') * (11 - i);
        }

        secondSum += firstDigit * 2;

        int secondRemainder = secondSum % 11;
        int secondDigit = secondRemainder < 2 ? 0 : 11 - secondRemainder;

        return digits + firstDigit + secondDigit;
    }

    private record OptionalValue(MatchingProcessingLease lease) {
        boolean isPresent() { return lease != null; }
    }
}
