package com.drivio.ride.domain;

import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.RidePricingPolicy;
import com.drivio.ride.domain.valueobject.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RidePricingPolicyTest {

    private final RidePricingPolicy pricingPolicy = new RidePricingPolicy();

    @Test
    void shouldCalculateStandardFareAndSplitItSeventyThirty() {
        var fare = pricingPolicy.calculateDistanceFare(RideCategory.STANDARD, new BigDecimal("10"));

        assertThat(fare.passengerAmount()).isEqualTo(Money.brl("20.00"));
        assertThat(fare.driverAmount()).isEqualTo(Money.brl("14.00"));
        assertThat(fare.platformCommission()).isEqualTo(Money.brl("6.00"));
    }

    @Test
    void shouldCalculateComfortFareAndSplitItSeventyThirty() {
        var fare = pricingPolicy.calculateDistanceFare(RideCategory.COMFORT, new BigDecimal("10"));

        assertThat(fare.passengerAmount()).isEqualTo(Money.brl("30.00"));
        assertThat(fare.driverAmount()).isEqualTo(Money.brl("21.00"));
        assertThat(fare.platformCommission()).isEqualTo(Money.brl("9.00"));
    }

    @Test
    void shouldCalculatePremiumFareAndSplitItSeventyThirty() {
        var fare = pricingPolicy.calculateDistanceFare(RideCategory.PREMIUM, new BigDecimal("10"));

        assertThat(fare.passengerAmount()).isEqualTo(Money.brl("40.00"));
        assertThat(fare.driverAmount()).isEqualTo(Money.brl("28.00"));
        assertThat(fare.platformCommission()).isEqualTo(Money.brl("12.00"));
    }

    @Test
    void shouldRoundPassengerFareToTwoDecimalPlacesBeforeSplitting() {
        var fare = pricingPolicy.calculateDistanceFare(RideCategory.STANDARD, new BigDecimal("1.237"));

        assertThat(fare.passengerAmount()).isEqualTo(Money.brl("2.47"));
        assertThat(fare.driverAmount().add(fare.platformCommission()))
                .isEqualTo(fare.passengerAmount());
    }

    @Test
    void shouldRejectNegativeBillableDistance() {
        assertThatThrownBy(() -> pricingPolicy.calculateDistanceFare(
                RideCategory.STANDARD, new BigDecimal("-0.01")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Billable distance cannot be negative");
    }

    @Test
    void shouldRejectNullCategoryOrDistance() {
        assertThatThrownBy(() -> pricingPolicy.calculateDistanceFare(null, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> pricingPolicy.calculateDistanceFare(RideCategory.STANDARD, null))
                .isInstanceOf(NullPointerException.class);
    }
}
