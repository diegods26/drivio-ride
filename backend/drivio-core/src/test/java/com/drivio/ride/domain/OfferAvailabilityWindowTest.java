package com.drivio.ride.domain;

import com.drivio.ride.domain.valueobject.OfferAvailabilityWindow;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class OfferAvailabilityWindowTest {
    private static final Instant OFFERED_AT = Instant.parse("2026-12-09T12:00:00Z");

    @Test
    void shouldStartTenSecondWindowWhenOfferBecomesAvailable() {
        OfferAvailabilityWindow window = OfferAvailabilityWindow.start(OFFERED_AT);
        assertEquals(OFFERED_AT, window.offeredAt());
        assertEquals(OFFERED_AT.plusSeconds(10), window.expiresAt());
    }

    @Test
    void shouldAcceptResponseOnlyInsideAvailabilityWindow() {
        OfferAvailabilityWindow window = OfferAvailabilityWindow.start(OFFERED_AT);
        assertFalse(window.acceptsResponseAt(OFFERED_AT.minusNanos(1)));
        assertTrue(window.acceptsResponseAt(OFFERED_AT));
        assertTrue(window.acceptsResponseAt(OFFERED_AT.plusSeconds(9)));
        assertFalse(window.acceptsResponseAt(OFFERED_AT.plusSeconds(10)));
    }

    @Test
    void shouldExpireAtExactTenSecondBoundary() {
        OfferAvailabilityWindow window = OfferAvailabilityWindow.start(OFFERED_AT);
        assertFalse(window.isExpiredAt(OFFERED_AT.plusSeconds(9)));
        assertTrue(window.isExpiredAt(OFFERED_AT.plusSeconds(10)));
    }

    @Test
    void shouldRejectAnIncorrectExpirationTime() {
        assertThrows(IllegalArgumentException.class, () -> new OfferAvailabilityWindow(
                OFFERED_AT, OFFERED_AT.plusSeconds(11)));
    }
}
