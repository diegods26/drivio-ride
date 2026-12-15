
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RideOfferAttemptExpirationClaimConcurrencyIntegrationTest {

    private static final int BATCH_SIZE = 100;

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-15T10:00:00Z");

    @Autowired
    private RideOfferAttemptRepository offerRepository;

    @Autowired
    private MatchingRoundRepository matchingRoundRepository;

    @Autowired
    private RideRepository rideRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldPreventTwoWorkersFromClaimingTheSameOfferConcurrently()
            throws Exception {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        // Primeiro, criamos e confirmamos os dados de teste.
        UUID attemptId = transactionTemplate.execute(status -> {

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
                            CREATED_AT
                    )
            );

            MatchingRound round = matchingRoundRepository.save(
                    MatchingRound.start(
                            ride.id(),
                            1,
                            MatchingStrategy.initial(RideCategory.STANDARD),
                            CREATED_AT
                    )
            );

            RideOfferAttempt attempt = offerRepository.save(
                    RideOfferAttempt.create(
                            round.id(),
                            ride.id(),
                            snapshot(driverId, CREATED_AT),
                            CREATED_AT
                    ).markDelivered(CREATED_AT.plusSeconds(1))
            );

            return attempt.id();
        });

        assertThat(attemptId).isNotNull();

        Instant now = CREATED_AT.plusSeconds(11);
        Instant leaseUntil = now.plusSeconds(30);

        UUID firstClaimToken = UUID.randomUUID();
        UUID secondClaimToken = UUID.randomUUID();

        CountDownLatch firstWorkerClaimed = new CountDownLatch(1);
        CountDownLatch releaseFirstWorker = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {

            // Worker A inicia uma transação independente.
            Future<List<UUID>> firstWorker = executor.submit(() ->
                    transactionTemplate.execute(status -> {

                        List<UUID> claimedIds =
                                offerRepository.claimDuePendingAttemptIds(
                                        now,
                                        leaseUntil,
                                        firstClaimToken,
                                        BATCH_SIZE
                                );

                        // O claim foi executado, mas a transação continua aberta.
                        // Portanto, o lock do registro permanece ativo.
                        firstWorkerClaimed.countDown();

                        awaitLatch(releaseFirstWorker);

                        return claimedIds;
                    })
            );

            // Esperamos até que A tenha reivindicado a oferta.
            assertThat(
                    firstWorkerClaimed.await(5, TimeUnit.SECONDS)
            ).isTrue();

            // Worker B executa seu claim em outra transação.
            Future<List<UUID>> secondWorker = executor.submit(() ->
                    transactionTemplate.execute(status ->
                            offerRepository.claimDuePendingAttemptIds(
                                    now.plusSeconds(1),
                                    leaseUntil.plusSeconds(1),
                                    secondClaimToken,
                                    BATCH_SIZE
                            )
                    )
            );

            // B deve terminar sem receber a oferta bloqueada por A.
            List<UUID> secondClaimedIds =
                    secondWorker.get(5, TimeUnit.SECONDS);

            assertThat(secondClaimedIds).isEmpty();

            // Liberamos A para concluir sua transação.
            releaseFirstWorker.countDown();

            List<UUID> firstClaimedIds =
                    firstWorker.get(5, TimeUnit.SECONDS);

            assertThat(firstClaimedIds)
                    .containsExactly(attemptId);

        } finally {
            // Evita deixar A bloqueado caso alguma assertion falhe.
            releaseFirstWorker.countDown();
            executor.shutdownNow();
        }
    }

    private UUID createUser(Role role) {

        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        String cpf = String.format(
                "%011d",
                Math.floorMod(
                        UUID.randomUUID().getMostSignificantBits(),
                        100_000_000_000L
                )
        );

        userRepository.save(
                new UserJpaEntity(
                        id,
                        "Expiration Concurrency Test",
                        "expiration-" + id + "@example.com",
                        cpf,
                        "encoded-password",
                        role,
                        true,
                        now,
                        now
                )
        );

        return id;
    }

    private RideRouteSnapshot snapshot(
            UUID driverId,
            Instant capturedAt
    ) {

        return new RideRouteSnapshot(
                driverId,
                new Coordinate(-23.55, -46.63),
                new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65),
                new RouteEstimate(1200, 240, "approach"),
                new RouteEstimate(4500, 900, "trip"),
                capturedAt
        );
    }

    private static void awaitLatch(CountDownLatch latch) {

        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for the first worker to be released"
                );
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "First worker was interrupted while holding the claim transaction",
                    exception
            );
        }
    }
}