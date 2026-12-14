package com.drivio.ride.domain.service;

import com.drivio.ride.domain.model.MatchingStrategyReason;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.MatchingStrategy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Decides the next strategy; it never changes a ride category without passenger confirmation. */
public final class MatchingStrategyPolicy {
    private static final BigDecimal RADIUS_INCREMENT_KM = new BigDecimal("5");
    private static final BigDecimal MAX_RADIUS_KM = new BigDecimal("15");
    private static final BigDecimal COMMISSION_STEP = new BigDecimal("5");
    private static final BigDecimal MIN_COMMISSION = new BigDecimal("20");

    public MatchingStrategy initialStrategy(RideCategory category) {
        return MatchingStrategy.initial(category);
    }

    /** Use only when a completed search found no eligible drivers, not when drivers declined. */
    public Optional<MatchingStrategy> afterNoEligibleDrivers(MatchingStrategy current) {
        if (current.category() != RideCategory.PREMIUM
                || current.searchRadiusKm().compareTo(MAX_RADIUS_KM) >= 0) {
            return Optional.empty();
        }
        BigDecimal nextRadius = current.searchRadiusKm().add(RADIUS_INCREMENT_KM)
                .min(MAX_RADIUS_KM);
        return Optional.of(new MatchingStrategy(current.category(), nextRadius,
                current.platformCommissionPercent(), MatchingStrategyReason.SEARCH_RADIUS_EXPANSION));
    }

    /** Use only after every offer in the round was declined or expired. */
    public Optional<MatchingStrategy> afterAllCandidatesRejected(MatchingStrategy current) {
        if (current.category() != RideCategory.PREMIUM
                || current.platformCommissionPercent().compareTo(MIN_COMMISSION) <= 0) {
            return Optional.empty();
        }
        BigDecimal nextCommission = current.platformCommissionPercent().subtract(COMMISSION_STEP);
        return Optional.of(new MatchingStrategy(current.category(), current.searchRadiusKm(),
                nextCommission, MatchingStrategyReason.COMMISSION_REDUCTION));
    }

    /** Alternatives are suggestions only; passenger confirmation is required to change category. */
    public List<RideCategory> suggestedAlternatives(RideCategory selectedCategory) {
        return switch (selectedCategory) {
            case STANDARD -> List.of(RideCategory.COMFORT, RideCategory.PREMIUM);
            case COMFORT -> List.of(RideCategory.PREMIUM);
            case PREMIUM -> List.of(RideCategory.COMFORT, RideCategory.STANDARD);
        };
    }
}
