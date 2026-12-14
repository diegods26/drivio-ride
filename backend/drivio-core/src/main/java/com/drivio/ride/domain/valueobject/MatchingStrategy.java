package com.drivio.ride.domain.valueobject;

import com.drivio.ride.domain.model.MatchingStrategyReason;
import com.drivio.ride.domain.model.RideCategory;

import java.math.BigDecimal;
import java.util.Objects;

/** Immutable commercial and geographic parameters for one matching round. */
public record MatchingStrategy(
        RideCategory category,
        BigDecimal searchRadiusKm,
        BigDecimal platformCommissionPercent,
        MatchingStrategyReason reason
) {
    private static final BigDecimal MIN_RADIUS_KM = new BigDecimal("5");
    private static final BigDecimal MAX_RADIUS_KM = new BigDecimal("15");
    private static final BigDecimal MIN_COMMISSION = new BigDecimal("20");
    private static final BigDecimal MAX_COMMISSION = new BigDecimal("30");

    public MatchingStrategy {
        Objects.requireNonNull(category, "Ride category is required");
        Objects.requireNonNull(searchRadiusKm, "Search radius is required");
        Objects.requireNonNull(platformCommissionPercent, "Platform commission is required");
        Objects.requireNonNull(reason, "Strategy reason is required");

        if (searchRadiusKm.compareTo(MIN_RADIUS_KM) < 0
                || searchRadiusKm.compareTo(MAX_RADIUS_KM) > 0) {
            throw new IllegalArgumentException("Search radius must be between 5 and 15 km");
        }
        if (platformCommissionPercent.compareTo(MIN_COMMISSION) < 0
                || platformCommissionPercent.compareTo(MAX_COMMISSION) > 0) {
            throw new IllegalArgumentException("Platform commission must be between 20% and 30%");
        }
        if (platformCommissionPercent.compareTo(new BigDecimal("20")) != 0
                && platformCommissionPercent.compareTo(new BigDecimal("25")) != 0
                && platformCommissionPercent.compareTo(new BigDecimal("30")) != 0) {
            throw new IllegalArgumentException("Platform commission must be 20%, 25% or 30%");
        }
        if (searchRadiusKm.compareTo(new BigDecimal("5")) != 0
                && searchRadiusKm.compareTo(new BigDecimal("10")) != 0
                && searchRadiusKm.compareTo(new BigDecimal("15")) != 0) {
            throw new IllegalArgumentException("Search radius must be 5, 10 or 15 km");
        }
        if (category != RideCategory.PREMIUM
                && searchRadiusKm.compareTo(MIN_RADIUS_KM) != 0) {
            throw new IllegalArgumentException("Only Premium matching can expand beyond 5 km");
        }
        if (category != RideCategory.PREMIUM
                && platformCommissionPercent.compareTo(MAX_COMMISSION) != 0) {
            throw new IllegalArgumentException("Commission reduction is only available for Premium");
        }
    }

    public static MatchingStrategy initial(RideCategory category) {
        return new MatchingStrategy(category, MIN_RADIUS_KM, MAX_COMMISSION,
                MatchingStrategyReason.INITIAL);
    }
}
