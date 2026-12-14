package com.drivio.ride.domain;

import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.model.RideOfferStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RideOfferAttemptTest {
    private static final Instant CREATED = Instant.parse("2026-12-04T15:00:00Z");
    private static final Instant DELIVERED = CREATED.plusSeconds(4);

    @Test
    void shouldCreatePendingOfferWithoutStartingResponseWindow() {
        RideOfferAttempt attempt = pending();
        assertEquals(RideOfferStatus.PENDING, attempt.status());
        assertTrue(attempt.matchingRoundId().isPresent());
        assertNull(attempt.deliveredAt());
        assertNull(attempt.expiresAt());
        assertNull(attempt.respondedAt());
    }

    @Test
    void shouldStartExactTenSecondWindowWhenDeliveryIsAcknowledged() {
        RideOfferAttempt delivered = pending().markDelivered(DELIVERED);
        assertEquals(DELIVERED, delivered.deliveredAt());
        assertEquals(DELIVERED.plusSeconds(10), delivered.expiresAt());
    }

    @Test
    void duplicateDeliveryAcknowledgmentMustNotExtendExpiration() {
        RideOfferAttempt delivered = pending().markDelivered(DELIVERED);
        RideOfferAttempt duplicate = delivered.markDelivered(DELIVERED.plusSeconds(5));
        assertSame(delivered, duplicate);
        assertEquals(DELIVERED.plusSeconds(10), duplicate.expiresAt());
    }

    @Test
    void shouldRestoreLegacyAttemptWithoutMatchingRoundAssociation() {
        RideOfferAttempt legacy = RideOfferAttempt.restore(UUID.randomUUID(), null, UUID.randomUUID(),
                snapshot(), RideOfferStatus.PENDING, CREATED, CREATED.plusSeconds(10), null);
        assertTrue(legacy.matchingRoundId().isEmpty());
        assertEquals(CREATED, legacy.deliveredAt());
    }

    @Test
    void shouldAcceptOnlyBeforeExpirationMeasuredFromDelivery() {
        RideOfferAttempt delivered = pending().markDelivered(DELIVERED);
        RideOfferAttempt accepted = delivered.accept(DELIVERED.plusSeconds(9));
        assertEquals(RideOfferStatus.ACCEPTED, accepted.status());
        assertEquals(DELIVERED.plusSeconds(9), accepted.respondedAt());
        assertThrows(IllegalStateException.class, () -> delivered.accept(DELIVERED.plusSeconds(10)));
    }

    @Test
    void shouldNotAcceptOrDeclineBeforeDelivery() {
        assertThrows(IllegalStateException.class, () -> pending().accept(CREATED.plusSeconds(1)));
        assertThrows(IllegalStateException.class, () -> pending().decline(CREATED.plusSeconds(1)));
    }

    @Test
    void shouldDeclineBeforeExpiration() {
        assertEquals(RideOfferStatus.DECLINED,
                pending().markDelivered(DELIVERED).decline(DELIVERED.plusSeconds(2)).status());
    }

    @Test
    void shouldNotDeclineAtOrAfterExpiration() {
        RideOfferAttempt delivered = pending().markDelivered(DELIVERED);
        assertThrows(IllegalStateException.class, () -> delivered.decline(DELIVERED.plusSeconds(10)));
    }

    @Test
    void shouldExpireOnlyAtOrAfterExpiration() {
        RideOfferAttempt delivered = pending().markDelivered(DELIVERED);
        assertThrows(IllegalStateException.class, () -> delivered.expire(DELIVERED.plusSeconds(9)));
        assertEquals(RideOfferStatus.EXPIRED, delivered.expire(DELIVERED.plusSeconds(10)).status());
    }

    @Test
    void shouldCancelPendingOfferBeforeDelivery() {
        RideOfferAttempt cancelled = pending().cancel(CREATED.plusSeconds(1));
        assertEquals(RideOfferStatus.CANCELLED, cancelled.status());
        assertNull(cancelled.deliveredAt());
        assertNull(cancelled.expiresAt());
    }

    @Test
    void shouldNotAllowSecondTransition() {
        RideOfferAttempt accepted = pending().markDelivered(DELIVERED).accept(DELIVERED.plusSeconds(1));
        assertThrows(IllegalStateException.class, () -> accepted.decline(DELIVERED.plusSeconds(2)));
    }

    private RideOfferAttempt pending() {
        return RideOfferAttempt.create(UUID.randomUUID(), UUID.randomUUID(), snapshot(), CREATED);
    }

    private RideRouteSnapshot snapshot() {
        return new RideRouteSnapshot(UUID.randomUUID(), new Coordinate(-23.55, -46.63),
                new Coordinate(-23.56, -46.64), new Coordinate(-23.57, -46.65),
                new RouteEstimate(1200, 240, "approach-polyline"),
                new RouteEstimate(4500, 900, "trip-polyline"), CREATED);
    }
}
