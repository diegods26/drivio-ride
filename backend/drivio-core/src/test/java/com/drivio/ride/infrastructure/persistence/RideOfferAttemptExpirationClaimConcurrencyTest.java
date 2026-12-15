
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
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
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
class RideOfferAttemptExpirationClaimConcurrencyTest {

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-15T13:00:00Z");

    private static final int BATCH_SIZE = 100;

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
    void shouldSkipOfferLockedByAnotherExpirationWorker() throws Exception {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        // Primeiro, criamos e confirmamos a oferta no banco.
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        UUID attemptId = transactionTemplate.execute(status -> {
            RideOfferAttempt attempt = createDeliveredPendingAttempt(
                    passengerId,
                    driverId,
                    CREATED_AT
            );

            return attempt.id();
        });

        assertThat(attemptId).isNotNull();

        Instant now = CREATED_AT.plusSeconds(11);
        Instant firstLeaseUntil = now.plusSeconds(30);

        UUID firstClaimToken = UUID.randomUUID();
        UUID secondClaimToken = UUID.randomUUID();

        CountDownLatch firstClaimAcquired = new CountDownLatch(1);
        CountDownLatch releaseFirstTransaction = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            // Worker A reivindica a oferta e mantém a transação aberta.
            Future<List<UUID>> firstWorker = executor.submit(() ->
                    transactionTemplate.execute(status -> {

                        List<UUID> claimed =
                                offerRepository.claimDuePendingAttemptIds(
                                        now,
                                        firstLeaseUntil,
                                        firstClaimToken,
                                        BATCH_SIZE
                                );

                        firstClaimAcquired.countDown();

                        try {
                            if (!releaseFirstTransaction.await(
                                    10,
                                    TimeUnit.SECONDS
                            )) {
                                throw new IllegalStateException(
                                        "Timeout aguardando liberação da primeira transação"
                                );
                            }
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(
                                    "Worker interrompido durante o teste",
                                    exception
                            );
                        }

                        return claimed;
                    })
            );

            // Garantimos que A já executou o UPDATE e mantém o lock.
            assertThat(firstClaimAcquired.await(
                    5,
                    TimeUnit.SECONDS
            )).isTrue();

            // Worker B executa em outra thread e outra transação.
            Future<List<UUID>> secondWorker = executor.submit(() ->
                    transactionTemplate.execute(status ->
                            offerRepository.claimDuePendingAttemptIds(
                                    now,
                                    now.plusSeconds(30),
                                    secondClaimToken,
                                    BATCH_SIZE
                            )
                    )
            );

            /*
             * Esta operação precisa terminar antes de liberarmos
             * a primeira transação.
             *
             * Se o SKIP LOCKED não funcionar, a segunda consulta
             * poderá ficar bloqueada aguardando o Worker A.
             */
            List<UUID> secondWorkerClaimed = secondWorker.get(
                    5,
                    TimeUnit.SECONDS
            );

            // Worker B não pode reivindicar a oferta de A.
            assertThat(secondWorkerClaimed)
                    .doesNotContain(attemptId);

            // Liberamos A somente depois de B concluir.
            releaseFirstTransaction.countDown();

            List<UUID> firstWorkerClaimed = firstWorker.get(
                    5,
                    TimeUnit.SECONDS
            );

            assertThat(firstWorkerClaimed)
                    .contains(attemptId);

        } finally {
            // Evita deixar o primeiro worker bloqueado se houver falha.
            releaseFirstTransaction.countDown();

            executor.shutdownNow();

            assertThat(executor.awaitTermination(
                    5,
                    TimeUnit.SECONDS
            )).isTrue();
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

    private RideOfferAttempt createDeliveredPendingAttempt(
            UUID passengerId,
            UUID driverId,
            Instant createdAt
    ) {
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

        return offerRepository.save(
                RideOfferAttempt.create(
                        round.id(),
                        ride.id(),
                        snapshot(driverId, createdAt),
                        createdAt
                ).markDelivered(createdAt.plusSeconds(1))
        );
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
}
