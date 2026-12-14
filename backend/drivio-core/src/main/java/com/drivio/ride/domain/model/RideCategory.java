package com.drivio.ride.domain.model;

import java.math.BigDecimal;

/** Commercial ride categories and their passenger price per kilometer. */
public enum RideCategory {

    STANDARD(new BigDecimal("2.00")),
    COMFORT(new BigDecimal("3.00")),
    PREMIUM(new BigDecimal("4.00"));

    private final BigDecimal pricePerKilometer;

    RideCategory(BigDecimal pricePerKilometer) {
        this.pricePerKilometer = pricePerKilometer;
    }

    public BigDecimal pricePerKilometer() {
        return pricePerKilometer;
    }
}
