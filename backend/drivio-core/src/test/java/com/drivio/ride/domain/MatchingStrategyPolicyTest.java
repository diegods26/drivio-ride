package com.drivio.ride.domain;

import com.drivio.ride.domain.model.MatchingStrategyReason;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import com.drivio.ride.domain.valueobject.MatchingStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MatchingStrategyPolicyTest {
    private final MatchingStrategyPolicy policy = new MatchingStrategyPolicy();

    @Test
    void shouldStartEveryCategoryAtFiveKmAndThirtyPercent() {
        for (RideCategory category : RideCategory.values()) {
            MatchingStrategy strategy = policy.initialStrategy(category);
            assertEquals(new BigDecimal("5"), strategy.searchRadiusKm());
            assertEquals(new BigDecimal("30"), strategy.platformCommissionPercent());
            assertEquals(MatchingStrategyReason.INITIAL, strategy.reason());
        }
    }

    @Test
    void shouldExpandPremiumSearchRadiusFromFiveToTenToFifteenKm() {
        MatchingStrategy fiveKm = policy.initialStrategy(RideCategory.PREMIUM);
        MatchingStrategy tenKm = policy.afterNoEligibleDrivers(fiveKm).orElseThrow();
        MatchingStrategy fifteenKm = policy.afterNoEligibleDrivers(tenKm).orElseThrow();

        assertEquals(new BigDecimal("10"), tenKm.searchRadiusKm());
        assertEquals(new BigDecimal("15"), fifteenKm.searchRadiusKm());
        assertEquals(new BigDecimal("30"), fifteenKm.platformCommissionPercent());
        assertEquals(MatchingStrategyReason.SEARCH_RADIUS_EXPANSION, fifteenKm.reason());
        assertTrue(policy.afterNoEligibleDrivers(fifteenKm).isEmpty());
    }

    @Test
    void shouldNotExpandRadiusForStandardOrComfort() {
        assertTrue(policy.afterNoEligibleDrivers(policy.initialStrategy(RideCategory.STANDARD)).isEmpty());
        assertTrue(policy.afterNoEligibleDrivers(policy.initialStrategy(RideCategory.COMFORT)).isEmpty());
    }

    @Test
    void shouldReducePremiumCommissionFromThirtyToTwentyFiveToTwentyPercent() {
        MatchingStrategy thirty = policy.initialStrategy(RideCategory.PREMIUM);
        MatchingStrategy twentyFive = policy.afterAllCandidatesRejected(thirty).orElseThrow();
        MatchingStrategy twenty = policy.afterAllCandidatesRejected(twentyFive).orElseThrow();

        assertEquals(new BigDecimal("25"), twentyFive.platformCommissionPercent());
        assertEquals(new BigDecimal("20"), twenty.platformCommissionPercent());
        assertEquals(new BigDecimal("5"), twenty.searchRadiusKm());
        assertEquals(MatchingStrategyReason.COMMISSION_REDUCTION, twenty.reason());
        assertTrue(policy.afterAllCandidatesRejected(twenty).isEmpty());
    }

    @Test
    void shouldNotReduceCommissionForNonPremiumCategories() {
        assertTrue(policy.afterAllCandidatesRejected(policy.initialStrategy(RideCategory.STANDARD)).isEmpty());
        assertTrue(policy.afterAllCandidatesRejected(policy.initialStrategy(RideCategory.COMFORT)).isEmpty());
    }

    @Test
    void shouldSuggestHigherCategoriesWithoutChangingSelectedCategory() {
        assertEquals(List.of(RideCategory.COMFORT, RideCategory.PREMIUM),
                policy.suggestedAlternatives(RideCategory.STANDARD));
        assertEquals(List.of(RideCategory.PREMIUM),
                policy.suggestedAlternatives(RideCategory.COMFORT));
        assertEquals(List.of(RideCategory.COMFORT, RideCategory.STANDARD),
                policy.suggestedAlternatives(RideCategory.PREMIUM));
    }

    @Test
    void shouldRejectInvalidStrategyParameters() {
        assertThrows(IllegalArgumentException.class, () -> new MatchingStrategy(
                RideCategory.PREMIUM, new BigDecimal("20"), new BigDecimal("30"), MatchingStrategyReason.INITIAL));
        assertThrows(IllegalArgumentException.class, () -> new MatchingStrategy(
                RideCategory.PREMIUM, new BigDecimal("5"), new BigDecimal("15"), MatchingStrategyReason.INITIAL));
        assertThrows(IllegalArgumentException.class, () -> new MatchingStrategy(
                RideCategory.STANDARD, new BigDecimal("10"), new BigDecimal("30"), MatchingStrategyReason.INITIAL));
    }
}
