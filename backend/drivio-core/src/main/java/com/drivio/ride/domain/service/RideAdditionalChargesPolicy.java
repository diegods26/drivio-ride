package com.drivio.ride.domain.service;

import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideChargeBreakdown;
import com.drivio.ride.domain.valueobject.RideFare;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Currency;
import java.util.Objects;

/** Calculates duration surcharges and boarding wait fees using server-measured durations. */
public final class RideAdditionalChargesPolicy {

    private static final Duration FIRST_DURATION_BLOCK = Duration.ofMinutes(10);
    private static final Duration DURATION_BLOCK = Duration.ofMinutes(10);
    private static final BigDecimal DURATION_SURCHARGE_PER_BLOCK = new BigDecimal("0.05");
    private static final Duration BOARDING_GRACE_PERIOD = Duration.ofMinutes(2);
    private static final Duration WAIT_BILLING_BLOCK = Duration.ofMinutes(1);
    private static final Money WAIT_FEE_PER_BLOCK = Money.brl("1.00");
    private static final BigDecimal PLATFORM_SHARE = new BigDecimal("0.30");
    private static final Currency CURRENCY = Currency.getInstance("BRL");

    public RideChargeBreakdown calculate(
            RideFare distanceFare,
            Duration estimatedTripDuration,
            Duration actualTripDuration,
            Duration boardingWaitDuration
    ) {
        Objects.requireNonNull(distanceFare, "Distance fare is required");
        requireNonNegative(estimatedTripDuration, "Estimated trip duration");
        requireNonNegative(actualTripDuration, "Actual trip duration");
        requireNonNegative(boardingWaitDuration, "Boarding wait duration");
        if (!distanceFare.passengerAmount().currency().equals(CURRENCY)) {
            throw new IllegalArgumentException("Ride pricing currently supports BRL only");
        }

        long surchargeBlocks = calculateDurationSurchargeBlocks(
                estimatedTripDuration, actualTripDuration
        );
        BigDecimal surchargeRate = DURATION_SURCHARGE_PER_BLOCK
                .multiply(BigDecimal.valueOf(surchargeBlocks));
        Money durationSurcharge = distanceFare.passengerAmount().multiply(surchargeRate);
        Money fareSubjectToCommission = distanceFare.passengerAmount().add(durationSurcharge);

        Money platformCommission = fareSubjectToCommission.multiply(PLATFORM_SHARE);
        Money driverDistanceAndDurationEarnings = new Money(
                fareSubjectToCommission.amount().subtract(platformCommission.amount()), CURRENCY
        );

        long waitBlocks = calculateStartedWaitMinutes(boardingWaitDuration);
        Money boardingWaitFee = WAIT_FEE_PER_BLOCK.multiply(BigDecimal.valueOf(waitBlocks));
        Money driverEarnings = driverDistanceAndDurationEarnings.add(boardingWaitFee);
        Money passengerTotal = fareSubjectToCommission.add(boardingWaitFee);

        return new RideChargeBreakdown(
                distanceFare.passengerAmount(), durationSurcharge, boardingWaitFee,
                passengerTotal, driverEarnings, platformCommission
        );
    }

    private static long calculateDurationSurchargeBlocks(Duration estimated, Duration actual) {
        Duration excess = actual.minus(estimated);
        if (excess.compareTo(FIRST_DURATION_BLOCK) < 0) {
            return 0;
        }
        // Agreed tariff tiers: 10m=5%, 11m=10%, 20m=10%, 21m=15%.
        Duration afterFirstBlock = excess.minus(FIRST_DURATION_BLOCK);
        long additionalBlocks = divideRoundedUp(afterFirstBlock, DURATION_BLOCK);
        return 1 + additionalBlocks;
    }

    private static long calculateStartedWaitMinutes(Duration wait) {
        if (wait.compareTo(BOARDING_GRACE_PERIOD) <= 0) {
            return 0;
        }
        return divideRoundedUp(wait.minus(BOARDING_GRACE_PERIOD), WAIT_BILLING_BLOCK);
    }

    private static long divideRoundedUp(Duration duration, Duration block) {
        long nanos = duration.toNanos();
        long blockNanos = block.toNanos();
        return BigDecimal.valueOf(nanos)
                .divide(BigDecimal.valueOf(blockNanos), 0, RoundingMode.CEILING)
                .longValueExact();
    }

    private static void requireNonNegative(Duration duration, String name) {
        Objects.requireNonNull(duration, name + " is required");
        if (duration.isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
