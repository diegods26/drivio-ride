package com.drivio.ride.domain.valueobject;

import java.util.Objects;

/** Final passenger charge and its allocation, keeping boarding wait fee separate. */
public record RideChargeBreakdown(
        Money distanceFare,
        Money durationSurcharge,
        Money boardingWaitFee,
        Money passengerTotal,
        Money driverEarnings,
        Money platformCommission
) {
    public RideChargeBreakdown {
        Objects.requireNonNull(distanceFare, "Distance fare is required");
        Objects.requireNonNull(durationSurcharge, "Duration surcharge is required");
        Objects.requireNonNull(boardingWaitFee, "Boarding wait fee is required");
        Objects.requireNonNull(passengerTotal, "Passenger total is required");
        Objects.requireNonNull(driverEarnings, "Driver earnings are required");
        Objects.requireNonNull(platformCommission, "Platform commission is required");

        Money expectedPassengerTotal = distanceFare.add(durationSurcharge).add(boardingWaitFee);
        if (!expectedPassengerTotal.equals(passengerTotal)) {
            throw new IllegalArgumentException("Passenger total does not match charge components");
        }
        if (!distanceFare.currency().equals(durationSurcharge.currency())
                || !distanceFare.currency().equals(boardingWaitFee.currency())
                || !distanceFare.currency().equals(driverEarnings.currency())
                || !distanceFare.currency().equals(platformCommission.currency())) {
            throw new IllegalArgumentException("Ride charge currencies must match");
        }
        if (!driverEarnings.add(platformCommission).equals(passengerTotal)) {
            throw new IllegalArgumentException("Driver earnings and platform commission must equal passenger total");
        }
        if (distanceFare.isNegative() || durationSurcharge.isNegative() || boardingWaitFee.isNegative()
                || driverEarnings.isNegative() || platformCommission.isNegative()) {
            throw new IllegalArgumentException("Ride charge amounts cannot be negative");
        }
    }
}
