package com.drivio.ride.domain;

import com.drivio.ride.domain.model.MatchingRound;
import com.drivio.ride.domain.model.MatchingRoundStatus;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MatchingRoundTest {
    private static final Instant CREATED = Instant.parse("2026-12-09T12:00:00Z");
    private final MatchingStrategyPolicy policy = new MatchingStrategyPolicy();

    @Test
    void shouldStartOpenRound() {
        MatchingRound round = MatchingRound.start(UUID.randomUUID(), 1,
                policy.initialStrategy(RideCategory.PREMIUM), CREATED);
        assertEquals(1, round.number());
        assertEquals(MatchingRoundStatus.OPEN, round.status());
        assertNull(round.completedAt());
    }

    @Test
    void shouldAdvanceCandidateScanOffsetOnlyWhileOpen() {
        MatchingRound advanced = openRound().advanceCandidateScanOffset(25);
        assertEquals(25, advanced.candidateScanOffset());
        assertEquals(0, openRound().candidateScanOffset());
        assertThrows(IllegalArgumentException.class, () -> openRound().advanceCandidateScanOffset(-1));
        assertThrows(IllegalStateException.class, () -> advanced.exhaust(CREATED.plusSeconds(1), 0)
                .advanceCandidateScanOffset(1));
    }

    @Test
    void shouldExhaustOnlyWhenNoOfferIsPending() {
        MatchingRound round = openRound();
        assertThrows(IllegalStateException.class, () -> round.exhaust(CREATED.plusSeconds(10), 1));
        MatchingRound exhausted = round.exhaust(CREATED.plusSeconds(10), 0);
        assertEquals(MatchingRoundStatus.EXHAUSTED, exhausted.status());
        assertEquals(CREATED.plusSeconds(10), exhausted.completedAt());
    }

    @Test
    void shouldAcceptAndCancelOpenRound() {
        assertEquals(MatchingRoundStatus.ACCEPTED,
                openRound().accept(CREATED.plusSeconds(3)).status());
        assertEquals(MatchingRoundStatus.CANCELLED,
                openRound().cancel(CREATED.plusSeconds(3)).status());
    }

    @Test
    void shouldNotAllowSecondCompletion() {
        MatchingRound exhausted = openRound().exhaust(CREATED.plusSeconds(10), 0);
        assertThrows(IllegalStateException.class, () -> exhausted.cancel(CREATED.plusSeconds(11)));
    }

    @Test
    void shouldRejectInvalidRoundNumberAndTime() {
        assertThrows(IllegalArgumentException.class, () -> MatchingRound.start(UUID.randomUUID(), 0,
                policy.initialStrategy(RideCategory.STANDARD), CREATED));
        assertThrows(IllegalArgumentException.class, () -> openRound().cancel(CREATED.minusSeconds(1)));
    }

    private MatchingRound openRound() {
        return MatchingRound.start(UUID.randomUUID(), 1,
                policy.initialStrategy(RideCategory.PREMIUM), CREATED);
    }
}
