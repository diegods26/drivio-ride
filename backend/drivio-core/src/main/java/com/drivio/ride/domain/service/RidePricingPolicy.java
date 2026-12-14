package com.drivio.ride.domain.service;

import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideFare;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

/** Applies the server-owned per-category kilometer price and 70/30 allocation. */
public final class RidePricingPolicy {

    private static final BigDecimal DRIVER_SHARE = new BigDecimal("0.70");
    private static final BigDecimal PLATFORM_SHARE = new BigDecimal("0.30");
    private static final Currency CURRENCY = Currency.getInstance("BRL");

    public RideFare calculateDistanceFare(RideCategory category, BigDecimal billableDistanceKm) {
        Objects.requireNonNull(category, "Ride category is required");
        Objects.requireNonNull(billableDistanceKm, "Billable distance is required");

        if (billableDistanceKm.signum() < 0) {
            throw new IllegalArgumentException("Billable distance cannot be negative");
        }

        Money passengerAmount = new Money(
                category.pricePerKilometer().multiply(billableDistanceKm), CURRENCY
        );
        // Calculate the platform share from the already-rounded passenger amount.
        // The driver's share is the remainder, ensuring the allocation always reconciles.
        Money platformCommission = passengerAmount.multiply(PLATFORM_SHARE);
        Money driverAmount = new Money(
                passengerAmount.amount().subtract(platformCommission.amount()), CURRENCY
        );

        return new RideFare(passengerAmount, driverAmount, platformCommission);
    }
}
