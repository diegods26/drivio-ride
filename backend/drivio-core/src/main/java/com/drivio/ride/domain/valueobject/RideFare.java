package com.drivio.ride.domain.valueobject;

import java.util.Objects;

/** Distance-fare allocation before duration surcharges and boarding wait fees. */
public record RideFare(
        Money passengerAmount,
        Money driverAmount,
        Money platformCommission
) {

    public RideFare {
        Objects.requireNonNull(passengerAmount, "Passenger amount is required");
        Objects.requireNonNull(driverAmount, "Driver amount is required");
        Objects.requireNonNull(platformCommission, "Platform commission is required");

        if (passengerAmount.isNegative() || driverAmount.isNegative() || platformCommission.isNegative()) {
            throw new IllegalArgumentException("Ride fare amounts cannot be negative");
        }
        if (!passengerAmount.currency().equals(driverAmount.currency())
                || !passengerAmount.currency().equals(platformCommission.currency())) {
            throw new IllegalArgumentException("Ride fare currencies must match");
        }
        if (driverAmount.add(platformCommission).amount().compareTo(passengerAmount.amount()) != 0) {
            throw new IllegalArgumentException("Driver amount and platform commission must equal passenger amount");
        }
    }
}
