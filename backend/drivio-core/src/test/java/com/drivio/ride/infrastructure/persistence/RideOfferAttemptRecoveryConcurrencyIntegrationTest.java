
package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import com.drivio.ride.domain.valueobject.RouteEstimate;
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
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RideOfferAttemptRecoveryConcurrencyIntegrationTest {

    @Autowired
    private RideOfferAttemptRepository offerRepository;

    @Autowired
    private MatchingRoundRepository matchingRoundRepository;

    @Autowired
    private RideRepository rideRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentWorkersMustClaimDifferentUndeliveredOffers() throws Exception {
        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt firstAttempt = createAttempt(createdAt, false);
        RideOfferAttempt secondAttempt = createAttempt(createdAt.plusMillis(1), false);

        Instant dispatchAt = Instant.now();
        Instant retryBefore = dispatchAt.minusSeconds(3);

        var pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            var firstWorker = pool.submit(() ->
                    claimAfterBarrier(dispatchAt, retryBefore, ready, start));

            var secondWorker = pool.submit(() ->
                    claimAfterBarrier(dispatchAt, retryBefore, ready, start));

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<RideOfferAttempt> firstBatch =
                    firstWorker.get(15, TimeUnit.SECONDS);

            List<RideOfferAttempt> secondBatch =
                    secondWorker.get(15, TimeUnit.SECONDS);

            assertThat(firstBatch).hasSize(1);
            assertThat(secondBatch).hasSize(1);

            assertThat(firstBatch.getFirst().id())
                    .isNotEqualTo(secondBatch.getFirst().id());

            assertThat(List.of(
                    firstBatch.getFirst().id(),
                    secondBatch.getFirst().id()
            )).containsExactlyInAnyOrder(
                    firstAttempt.id(),
                    secondAttempt.id()
            );

        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentWorkersMustExpireTheSameOfferExactlyOnce() throws Exception {
        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt deliveredAttempt = createAttempt(createdAt, true);

        UUID claimToken = UUID.randomUUID();

        var pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);


        try {
            var firstWorker = pool.submit(() ->
                    expireAfterBarrier(
                            deliveredAttempt.id(),
                            claimToken,
                            ready,
                            start
                    ));

            var secondWorker = pool.submit(() ->
                    expireAfterBarrier(
                            deliveredAttempt.id(),
                            claimToken,
                            ready,
                            start
                    ));

            assertThat(
                    offerRepository.claimDuePendingAttemptIds(
                            java.time.Duration.ofSeconds(30),
                            claimToken,
                            100
                    )
            ).contains(deliveredAttempt.id());

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Boolean> outcomes = List.of(
                    firstWorker.get(15, TimeUnit.SECONDS),
                    secondWorker.get(15, TimeUnit.SECONDS)
            );

            assertThat(outcomes)
                    .containsExactlyInAnyOrder(true, false);

            assertThat(offerRepository.findById(deliveredAttempt.id()))
                    .isPresent()
                    .get()
                    .extracting(RideOfferAttempt::status)
                    .isEqualTo(RideOfferStatus.EXPIRED);

        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void workerMustNotProcessOfferAfterLosingExpirationLease() {

        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt attempt = createAttempt(createdAt, true);

        UUID tokenA = UUID.randomUUID();
        UUID tokenB = UUID.randomUUID();

        // Worker A reivindica a oferta.
        List<UUID> firstClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                tokenA,
                100
        );

        assertThat(firstClaim).contains(attempt.id());

        // Simulamos o vencimento do lease de A.
        int updated = jdbcTemplate.update("""
        UPDATE ride_offer_attempts
           SET expiration_claimed_until =
               statement_timestamp() - INTERVAL '1 second'
         WHERE id = ?
        """, attempt.id());

        assertThat(updated).isEqualTo(1);

        // Worker B reivindica a mesma oferta.
        List<UUID> secondClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                tokenB,
                100
        );

        assertThat(secondClaim).contains(attempt.id());

        // Worker A tenta processar depois de perder o lease.
        boolean workerAExpired =
                offerRepository.expireIfDue(attempt.id(), tokenA);

        // Worker B também tenta processar.
        boolean workerBExpired =
                offerRepository.expireIfDue(attempt.id(), tokenB);

        assertThat(workerAExpired).isFalse();
        assertThat(workerBExpired).isTrue();

        assertThat(offerRepository.findById(attempt.id()))
                .isPresent()
                .get()
                .extracting(RideOfferAttempt::status)
                .isEqualTo(RideOfferStatus.EXPIRED);
    }

    private List<RideOfferAttempt> claimAfterBarrier(
            Instant dispatchAt,
            Instant retryBefore,
            CountDownLatch ready,
            CountDownLatch start
    ) throws InterruptedException {

        ready.countDown();

        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException(
                    "Timed out waiting for concurrent dispatch start"
            );
        }

        return offerRepository.claimNextPendingUndeliveredForDispatch(
                dispatchAt,
                retryBefore,
                1
        );
    }

    private boolean expireAfterBarrier(
            UUID attemptId,
            UUID claimToken,
            CountDownLatch ready,
            CountDownLatch start
    ) throws InterruptedException {

        ready.countDown();

        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException(
                    "Timed out waiting for concurrent expiration start"
            );
        }

        return offerRepository.expireIfDue(attemptId, claimToken);
    }

    private RideOfferAttempt createAttempt(
            Instant createdAt,
            boolean delivered
    ) {

        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Ride ride = rideRepository.save(
                Ride.request(
                        passengerId,
                        new RideRoute(
                                new Coordinate(-23.56, -46.64),
                                new Coordinate(-23.57, -46.65)
                        ),
                        new FareEstimate(
                                Money.brl("30.00"),
                                8.0,
                                "TEST"
                        ),
                        createdAt
                )
        );

        MatchingRound round = matchingRoundRepository.save(
                MatchingRound.start(
                        ride.id(),
                        1,
                        MatchingStrategy.initial(RideCategory.STANDARD),
                        createdAt
                )
        );

        RideRouteSnapshot snapshot = new RideRouteSnapshot(
                driverId,
                new Coordinate(-23.55, -46.63),
                new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65),
                new RouteEstimate(1_200, 240, "approach"),
                new RouteEstimate(4_500, 900, "trip"),
                createdAt
        );

        RideOfferAttempt attempt = RideOfferAttempt.create(
                round.id(),
                ride.id(),
                snapshot,
                createdAt
        );

        if (delivered) {
            attempt = attempt.markDelivered(
                    createdAt.plusSeconds(1)
            );
        }

        return offerRepository.save(attempt);
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        userRepository.save(
                new UserJpaEntity(
                        id,
                        "Offer Recovery Concurrency",
                        "offer-recovery-" + id + "@example.com",
                        validCpf(id),
                        "encoded-password",
                        role,
                        true,
                        now,
                        now
                )
        );

        return id;
    }

    private static String validCpf(UUID seed) {
        long value = Math.floorMod(
                seed.getMostSignificantBits(),
                1_000_000_000L
        );

        String digits = String.format("%09d", value);

        int firstSum = 0;

        for (int i = 0; i < 9; i++) {
            firstSum += (digits.charAt(i) - '0') * (10 - i);
        }

        int firstRemainder = firstSum % 11;
        int firstDigit = firstRemainder < 2
                ? 0
                : 11 - firstRemainder;

        int secondSum = 0;

        for (int i = 0; i < 9; i++) {
            secondSum += (digits.charAt(i) - '0') * (11 - i);
        }

        secondSum += firstDigit * 2;

        int secondRemainder = secondSum % 11;
        int secondDigit = secondRemainder < 2
                ? 0
                : 11 - secondRemainder;

        return digits + firstDigit + secondDigit;
    }
}
