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
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class RideOfferAttemptJpaAdapterIntegrationTest {
    @Autowired private RideOfferAttemptRepository offerRepository;
    @Autowired private MatchingRoundRepository matchingRoundRepository;
    @Autowired private RideRepository rideRepository;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void shouldPersistAndRestoreOfferStatusAndImmutableRouteSnapshot() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant createdAt = Instant.parse("2026-12-04T15:00:00Z");
        Ride ride = rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("25.00"), 7.0, "TEST"), createdAt));
        RideRouteSnapshot snapshot = new RideRouteSnapshot(driverId,
                new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65), new RouteEstimate(1200, 240, "approach"),
                new RouteEstimate(4500, 900, "trip"), createdAt);

        MatchingRound round = matchingRoundRepository.save(MatchingRound.start(ride.id(), 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        RideOfferAttempt saved = offerRepository.save(
                RideOfferAttempt.create(round.id(), ride.id(), snapshot, createdAt).markDelivered(createdAt.plusSeconds(3)));
        entityManager.flush();
        entityManager.clear();

        RideOfferAttempt restored = offerRepository.findById(saved.id()).orElseThrow();
        assertThat(restored.status()).isEqualTo(saved.status());
        assertThat(restored.matchingRoundId()).contains(round.id());
        assertThat(restored.deliveredAt()).isEqualTo(createdAt.plusSeconds(3));
        assertThat(restored.expiresAt()).isEqualTo(createdAt.plusSeconds(13));
        assertThat(restored.routeSnapshot().driverLocationAtOffer()).isEqualTo(new Coordinate(-23.55, -46.63));
        assertThat(restored.routeSnapshot().driverToPickup().encodedGeometry()).isEqualTo("approach");
        assertThat(restored.routeSnapshot().pickupToDestination().encodedGeometry()).isEqualTo("trip");
        assertThat(restored.routeSnapshot().billableDistanceKilometers()).isEqualByComparingTo("5.700");
    }



    @Test
    void shouldAtomicallyAcceptOfferAndAssignRideToExactlyOneDriver() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant requestedAt = Instant.parse("2026-12-11T10:00:00Z");
        Ride requested = rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("30.00"), 8.0, "TEST"), requestedAt));
        Ride matching = rideRepository.save(requested.beginMatching(requestedAt.plusSeconds(1)));
        MatchingRound round = matchingRoundRepository.save(MatchingRound.start(
                matching.id(), 1, MatchingStrategy.initial(RideCategory.STANDARD), requestedAt.plusSeconds(1)));
        RideOfferAttempt attempt = offerRepository.save(RideOfferAttempt.create(
                round.id(), matching.id(), snapshot(driverId, requestedAt.plusSeconds(2)), requestedAt.plusSeconds(2))
                .markDelivered(requestedAt.plusSeconds(3)));
        entityManager.flush();
        entityManager.clear();

        assertThat(offerRepository.acceptAndAssignRide(
                attempt.id(), driverId, requestedAt.plusSeconds(4))).isTrue();
        assertThat(offerRepository.acceptAndAssignRide(
                attempt.id(), driverId, requestedAt.plusSeconds(5))).isFalse();

        entityManager.clear();
        Ride persistedRide = rideRepository.findById(matching.id()).orElseThrow();
        RideOfferAttempt persistedAttempt = offerRepository.findById(attempt.id()).orElseThrow();
        assertThat(persistedRide.status()).isEqualTo(com.drivio.ride.domain.model.RideStatus.ACCEPTED);
        assertThat(persistedRide.driverId()).isEqualTo(driverId);
        assertThat(persistedAttempt.status()).isEqualTo(com.drivio.ride.domain.model.RideOfferStatus.ACCEPTED);
        assertThat(persistedAttempt.respondedAt()).isEqualTo(requestedAt.plusSeconds(4));
    }

    @Test
    void shouldExpireOnlyDeliveredPendingOffersWhoseDeadlineHasElapsed() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Instant createdAt = Instant.now().minusSeconds(30);

        Ride ride = rideRepository.save(Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.56, -46.64),
                        new Coordinate(-23.57, -46.65)
                ),
                new FareEstimate(Money.brl("30.00"), 8.0, "TEST"),
                createdAt
        ));

        MatchingRound round = matchingRoundRepository.save(
                MatchingRound.start(
                        ride.id(),
                        1,
                        MatchingStrategy.initial(RideCategory.STANDARD),
                        createdAt
                )
        );

        RideOfferAttempt attempt = offerRepository.save(
                RideOfferAttempt.create(
                        round.id(),
                        ride.id(),
                        snapshot(driverId, createdAt),
                        createdAt
                ).markDelivered(createdAt.plusSeconds(1))
        );

        entityManager.flush();
        entityManager.clear();

        UUID claimToken = UUID.randomUUID();

        assertThat(
                offerRepository.claimDuePendingAttemptIds(
                        Duration.ofSeconds(30),
                        claimToken,
                        100
                )
        ).contains(attempt.id());

        assertThat(
                offerRepository.expireIfDue(attempt.id(), claimToken)
        ).isTrue();

        assertThat(
                offerRepository.expireIfDue(attempt.id(), claimToken)
        ).isFalse();

        entityManager.clear();

        RideOfferAttempt expired =
                offerRepository.findById(attempt.id()).orElseThrow();

        assertThat(expired.status())
                .isEqualTo(com.drivio.ride.domain.model.RideOfferStatus.EXPIRED);

        assertThat(expired.respondedAt()).isNotNull();
    }

    @Test
    void shouldClaimUndeliveredAttemptOnceAndPersistDeliveryAcknowledgementAtomically() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant createdAt = Instant.parse("2026-12-10T10:00:00Z");
        Ride ride = rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("30.00"), 8.0, "TEST"), createdAt));
        MatchingRound round = matchingRoundRepository.save(MatchingRound.start(ride.id(), 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        RideOfferAttempt attempt = offerRepository.save(RideOfferAttempt.create(
                round.id(), ride.id(), snapshot(driverId, createdAt), createdAt));
        entityManager.flush();
        entityManager.clear();

        Instant firstDispatchAt = createdAt.plusSeconds(1);
        assertThat(offerRepository.claimPendingUndeliveredForDispatch(
                attempt.id(), firstDispatchAt, firstDispatchAt.minusSeconds(3))).isPresent();
        assertThat(offerRepository.claimPendingUndeliveredForDispatch(
                attempt.id(), firstDispatchAt.plusSeconds(1), firstDispatchAt.minusSeconds(2))).isEmpty();

        Instant deliveredAt = createdAt.plusSeconds(5);
        assertThat(offerRepository.markDeliveredIfPendingAndUndelivered(
                attempt.id(), driverId, deliveredAt, deliveredAt.plusSeconds(10))).isTrue();
        assertThat(offerRepository.markDeliveredIfPendingAndUndelivered(
                attempt.id(), driverId, deliveredAt.plusSeconds(1), deliveredAt.plusSeconds(11))).isFalse();

        entityManager.clear();
        RideOfferAttempt restored = offerRepository.findById(attempt.id()).orElseThrow();
        assertThat(restored.deliveredAt()).isEqualTo(deliveredAt);
        assertThat(restored.expiresAt()).isEqualTo(deliveredAt.plusSeconds(10));
    }


    @Test
    void shouldClaimUndeliveredAttemptsInBoundedNonOverlappingBatches() {
        UUID firstPassengerId = createUser(Role.PASSENGER);
        UUID secondPassengerId = createUser(Role.PASSENGER);
        UUID firstDriverId = createUser(Role.DRIVER);
        UUID secondDriverId = createUser(Role.DRIVER);
        Instant createdAt = Instant.parse("2026-12-10T11:00:00Z");
        Ride firstRide = rideRepository.save(Ride.request(firstPassengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("28.00"), 7.0, "TEST"), createdAt));
        Ride secondRide = rideRepository.save(Ride.request(secondPassengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("28.00"), 7.0, "TEST"), createdAt));
        MatchingRound firstRound = matchingRoundRepository.save(MatchingRound.start(firstRide.id(), 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        MatchingRound secondRound = matchingRoundRepository.save(MatchingRound.start(secondRide.id(), 1,
                MatchingStrategy.initial(RideCategory.STANDARD), createdAt));
        RideOfferAttempt first = offerRepository.save(RideOfferAttempt.create(
                firstRound.id(), firstRide.id(), snapshot(firstDriverId, createdAt), createdAt));
        RideOfferAttempt second = offerRepository.save(RideOfferAttempt.create(
                secondRound.id(), secondRide.id(), snapshot(secondDriverId, createdAt), createdAt));
        entityManager.flush();
        entityManager.clear();

        Instant dispatchAt = createdAt.plusSeconds(1);
        var firstBatch = offerRepository.claimNextPendingUndeliveredForDispatch(
                dispatchAt, dispatchAt.minusSeconds(3), 1);
        var secondBatch = offerRepository.claimNextPendingUndeliveredForDispatch(
                dispatchAt.plusSeconds(1), dispatchAt.minusSeconds(2), 1);

        assertThat(firstBatch).hasSize(1);
        assertThat(secondBatch).hasSize(1);
        assertThat(firstBatch.get(0).id()).isNotEqualTo(secondBatch.get(0).id());
        assertThat(List.of(first.id(), second.id()))
                .contains(firstBatch.get(0).id(), secondBatch.get(0).id());
    }

    @Test
    void shouldAllowTheSameDriverToReceiveAnotherOfferInANewMatchingRound() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant firstCreatedAt = Instant.parse("2026-12-09T13:00:00Z");
        Ride ride = rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("40.00"), 10.0, "TEST"), firstCreatedAt));

        MatchingRound firstRound = matchingRoundRepository.save(MatchingRound.start(ride.id(), 1,
                MatchingStrategy.initial(RideCategory.PREMIUM), firstCreatedAt));
        RideOfferAttempt firstAttempt = RideOfferAttempt.create(firstRound.id(), ride.id(),
                snapshot(driverId, firstCreatedAt), firstCreatedAt).markDelivered(firstCreatedAt.plusSeconds(1))
                .decline(firstCreatedAt.plusSeconds(2));
        offerRepository.save(firstAttempt);
        matchingRoundRepository.save(firstRound.exhaust(firstCreatedAt.plusSeconds(11), 0));

        Instant secondCreatedAt = firstCreatedAt.plusSeconds(12);
        MatchingStrategy reducedCommission = new MatchingStrategy(RideCategory.PREMIUM,
                new java.math.BigDecimal("5.0"), new java.math.BigDecimal("25.00"),
                com.drivio.ride.domain.model.MatchingStrategyReason.COMMISSION_REDUCTION);
        MatchingRound secondRound = matchingRoundRepository.save(MatchingRound.start(ride.id(), 2,
                reducedCommission, secondCreatedAt));
        RideOfferAttempt secondAttempt = offerRepository.save(RideOfferAttempt.create(secondRound.id(),
                ride.id(), snapshot(driverId, secondCreatedAt), secondCreatedAt));
        entityManager.flush();
        entityManager.clear();

        assertThat(offerRepository.findByRideIdOrderByCreatedAt(ride.id())).hasSize(2);
        assertThat(offerRepository.findByMatchingRoundIdOrderByCreatedAt(firstRound.id())).hasSize(1);
        assertThat(offerRepository.findByMatchingRoundIdOrderByCreatedAt(secondRound.id()))
                .extracting(RideOfferAttempt::id).containsExactly(secondAttempt.id());
        assertThat(offerRepository.existsByMatchingRoundIdAndDriverId(firstRound.id(), driverId)).isTrue();
        assertThat(offerRepository.existsByMatchingRoundIdAndDriverId(secondRound.id(), driverId)).isTrue();
    }

    @Test
    void shouldRejectOfferingToTheSameDriverTwiceWithinOneMatchingRound() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);
        Instant createdAt = Instant.parse("2026-12-09T13:20:00Z");
        Ride ride = rideRepository.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65)),
                new FareEstimate(Money.brl("40.00"), 10.0, "TEST"), createdAt));
        MatchingRound round = matchingRoundRepository.save(MatchingRound.start(ride.id(), 1,
                MatchingStrategy.initial(RideCategory.PREMIUM), createdAt));

        offerRepository.save(RideOfferAttempt.create(round.id(), ride.id(),
                snapshot(driverId, createdAt), createdAt).markDelivered(createdAt).decline(createdAt.plusSeconds(1)));
        offerRepository.save(RideOfferAttempt.create(round.id(), ride.id(),
                snapshot(driverId, createdAt.plusSeconds(2)), createdAt.plusSeconds(2)));

        org.assertj.core.api.Assertions.assertThatThrownBy(entityManager::flush)
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("uk_ride_offer_attempts_round_driver");
    }

    @Test
    void shouldDelayFailedExpirationUntilItsPersistedRetryTime() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt attempt = createDeliveredPendingAttempt(
                passengerId,
                driverId,
                createdAt
        );

        UUID firstClaimToken = UUID.randomUUID();
        UUID secondClaimToken = UUID.randomUUID();

        List<UUID> firstClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                firstClaimToken,
                100
        );

        assertThat(firstClaim).contains(attempt.id());

        assertThat(offerRepository.scheduleExpirationRetry(
                attempt.id(),
                Duration.ofSeconds(5),
                firstClaimToken
        )).isTrue();

        entityManager.clear();

        List<UUID> immediateClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                secondClaimToken,
                100
        );

        assertThat(immediateClaim).doesNotContain(attempt.id());

        entityManager.createNativeQuery("""
            UPDATE ride_offer_attempts
               SET expiration_retry_at = statement_timestamp() - INTERVAL '1 second'
             WHERE id = :attemptId
            """)
                .setParameter("attemptId", attempt.id())
                .executeUpdate();

        entityManager.clear();

        List<UUID> retryClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                secondClaimToken,
                100
        );

        assertThat(retryClaim).contains(attempt.id());
    }

    @Test
    void shouldNotAllowAnotherWorkerToClaimAnOfferWithAnActiveLease() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt attempt = createDeliveredPendingAttempt(
                passengerId,
                driverId,
                createdAt
        );

        UUID firstClaimToken = UUID.randomUUID();
        UUID secondClaimToken = UUID.randomUUID();

        List<UUID> firstClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                firstClaimToken,
                100
        );

        assertThat(firstClaim).contains(attempt.id());

        List<UUID> secondClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                secondClaimToken,
                100
        );

        assertThat(secondClaim).doesNotContain(attempt.id());
    }

    @Test
    void shouldAllowAnotherWorkerToClaimAnOfferAfterLeaseExpiration() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt attempt = createDeliveredPendingAttempt(
                passengerId,
                driverId,
                createdAt
        );

        UUID firstClaimToken = UUID.randomUUID();
        UUID secondClaimToken = UUID.randomUUID();

        List<UUID> firstClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                firstClaimToken,
                100
        );

        assertThat(firstClaim).contains(attempt.id());

        entityManager.createNativeQuery("""
            UPDATE ride_offer_attempts
               SET expiration_claimed_until = statement_timestamp() - INTERVAL '1 second'
             WHERE id = :attemptId
            """)
                .setParameter("attemptId", attempt.id())
                .executeUpdate();

        entityManager.clear();

        List<UUID> secondClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                secondClaimToken,
                100
        );

        assertThat(secondClaim).contains(attempt.id());
    }

    @Test
    void shouldRejectRetrySchedulingFromAnOldClaimToken() {
        UUID passengerId = createUser(Role.PASSENGER);
        UUID driverId = createUser(Role.DRIVER);

        Instant createdAt = Instant.now().minusSeconds(30);

        RideOfferAttempt attempt = createDeliveredPendingAttempt(
                passengerId,
                driverId,
                createdAt
        );

        UUID oldClaimToken = UUID.randomUUID();
        UUID currentClaimToken = UUID.randomUUID();

        List<UUID> firstClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                oldClaimToken,
                100
        );

        assertThat(firstClaim).contains(attempt.id());

        entityManager.createNativeQuery("""
            UPDATE ride_offer_attempts
               SET expiration_claimed_until = statement_timestamp() - INTERVAL '1 second'
             WHERE id = :attemptId
            """)
                .setParameter("attemptId", attempt.id())
                .executeUpdate();

        entityManager.clear();

        List<UUID> secondClaim = offerRepository.claimDuePendingAttemptIds(
                Duration.ofSeconds(30),
                currentClaimToken,
                100
        );

        assertThat(secondClaim).contains(attempt.id());

        assertThat(offerRepository.scheduleExpirationRetry(
                attempt.id(),
                Duration.ofSeconds(5),
                oldClaimToken
        )).isFalse();
    }

    private RideRouteSnapshot snapshot(UUID driverId, Instant capturedAt) {
        return new RideRouteSnapshot(driverId,
                new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65), new RouteEstimate(1200, 240, "approach"),
                new RouteEstimate(4500, 900, "trip"), capturedAt);
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String cpf = String.format("%011d",
                Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 100_000_000_000L));
        userRepository.save(new UserJpaEntity(id, "Offer Test", "offer-" + id + "@example.com",
                cpf, "encoded-password", role, true, now, now));
        return id;
    }

    private RideOfferAttempt createDeliveredPendingAttempt(
            UUID passengerId,
            UUID driverId,
            Instant createdAt
    ) {
        Ride ride = rideRepository.save(Ride.request(
                passengerId,
                new RideRoute(
                        new Coordinate(-23.56, -46.64),
                        new Coordinate(-23.57, -46.65)
                ),
                new FareEstimate(Money.brl("30.00"), 8.0, "TEST"),
                createdAt
        ));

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

}
