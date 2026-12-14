package com.drivio.ride.infrastructure.persistence;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import com.drivio.ride.application.port.out.MatchingCandidateSnapshotRepository;
import com.drivio.ride.application.port.out.MatchingRoundRepository;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class MatchingCandidateSnapshotJdbcAdapterIntegrationTest {

    private static final AtomicLong CPF_SEQUENCE = new AtomicLong(100_000);
    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    @Autowired private MatchingCandidateSnapshotRepository snapshots;
    @Autowired private MatchingRoundRepository rounds;
    @Autowired private RideRepository rides;
    @Autowired private UserJpaRepository users;

    @Test
    void shouldPersistTheFirstProximityOrderAndIgnoreLaterReinitialization() {
        MatchingRound round = createRound();
        UUID nearest = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        assertThat(snapshots.exists(round.id())).isFalse();
        assertThat(snapshots.createIfAbsent(round.id(), List.of(nearest, second, third, second))).isTrue();
        assertThat(snapshots.exists(round.id())).isTrue();

        // A retry with a different Redis ordering must never rewrite the original snapshot.
        assertThat(snapshots.createIfAbsent(round.id(), List.of(third, second, nearest))).isFalse();
        assertThat(snapshots.findPage(round.id(), 0, 2)).containsExactly(nearest, second);
        assertThat(snapshots.findPage(round.id(), 2, 2)).containsExactly(third);
        assertThat(snapshots.findPage(round.id(), 3, 2)).isEmpty();
    }

    @Test
    void shouldPersistAnEmptySnapshotSoAnEmptyGeoResultIsNotRequeried() {
        MatchingRound round = createRound();

        assertThat(snapshots.createIfAbsent(round.id(), List.of())).isTrue();
        assertThat(snapshots.exists(round.id())).isTrue();
        assertThat(snapshots.createIfAbsent(round.id(), List.of(UUID.randomUUID()))).isFalse();
        assertThat(snapshots.findPage(round.id(), 0, 10)).isEmpty();
    }

    private MatchingRound createRound() {
        UUID passengerId = createUser(Role.PASSENGER);
        Ride ride = rides.save(Ride.request(passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("20.00"), 5.0, "TEST"), NOW).beginMatching(NOW.plusSeconds(1)));
        return rounds.save(MatchingRound.start(ride.id(), 1,
                com.drivio.ride.domain.valueobject.MatchingStrategy.initial(RideCategory.STANDARD), NOW));
    }

    private UUID createUser(Role role) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String cpf = String.format("%011d", CPF_SEQUENCE.incrementAndGet());
        users.save(new UserJpaEntity(id, "Snapshot Test", "snapshot-" + id + "@example.com", cpf,
                "encoded-password", role, true, now, now));
        return id;
    }
}
