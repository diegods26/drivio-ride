package com.drivio.ride.domain;

import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.service.RideAdditionalChargesPolicy;
import com.drivio.ride.domain.service.RidePricingPolicy;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideFare;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RideAdditionalChargesPolicyTest {

    private final RidePricingPolicy pricingPolicy = new RidePricingPolicy();
    private final RideAdditionalChargesPolicy additionalChargesPolicy = new RideAdditionalChargesPolicy();
    private final RideFare premiumTenKilometers = pricingPolicy.calculateDistanceFare(
            RideCategory.PREMIUM, new BigDecimal("10")
    );

    @Test
    void shouldApplyDurationSurchargeAccordingToAgreedBoundaries() {
        assertDurationSurcharge(Duration.ofMinutes(20), Money.brl("0.00"));
        assertDurationSurcharge(Duration.ofMinutes(29), Money.brl("0.00"));
        assertDurationSurcharge(Duration.ofMinutes(30), Money.brl("2.00"));
        assertDurationSurcharge(Duration.ofMinutes(31), Money.brl("4.00"));
        assertDurationSurcharge(Duration.ofMinutes(40), Money.brl("4.00"));
        assertDurationSurcharge(Duration.ofMinutes(41), Money.brl("6.00"));
    }

    @Test
    void shouldNotChargeDurationSurchargeWhenActualDurationIsBelowEstimate() {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), Duration.ofMinutes(15), Duration.ZERO
        );

        assertThat(result.durationSurcharge()).isEqualTo(Money.brl("0.00"));
    }

    @Test
    void shouldGiveTwoMinutesOfBoardingWaitAsGracePeriod() {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), Duration.ofMinutes(20), Duration.ofMinutes(2)
        );

        assertThat(result.boardingWaitFee()).isEqualTo(Money.brl("0.00"));
    }

    @Test
    void shouldChargeOneRealForAnyStartedMinuteAfterBoardingGracePeriod() {
        assertWaitFee(Duration.ofSeconds(120), Money.brl("0.00"));
        assertWaitFee(Duration.ofSeconds(121), Money.brl("1.00"));
        assertWaitFee(Duration.ofMinutes(3), Money.brl("1.00"));
        assertWaitFee(Duration.ofSeconds(181), Money.brl("2.00"));
    }

    @Test
    void shouldAllocateBoardingWaitFeeEntirelyToDriver() {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), Duration.ofMinutes(20), Duration.ofMinutes(5)
        );

        assertThat(result.boardingWaitFee()).isEqualTo(Money.brl("3.00"));
        assertThat(result.driverEarnings()).isEqualTo(Money.brl("31.00"));
        assertThat(result.platformCommission()).isEqualTo(Money.brl("12.00"));
        assertThat(result.passengerTotal()).isEqualTo(Money.brl("43.00"));
    }

    @Test
    void shouldCombineDurationSurchargeAndBoardingWaitFeeWithoutCommissionOnWait() {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), Duration.ofMinutes(40), Duration.ofMinutes(5)
        );

        assertThat(result.distanceFare()).isEqualTo(Money.brl("40.00"));
        assertThat(result.durationSurcharge()).isEqualTo(Money.brl("4.00"));
        assertThat(result.boardingWaitFee()).isEqualTo(Money.brl("3.00"));
        assertThat(result.passengerTotal()).isEqualTo(Money.brl("47.00"));
        assertThat(result.driverEarnings()).isEqualTo(Money.brl("33.80"));
        assertThat(result.platformCommission()).isEqualTo(Money.brl("13.20"));
    }

    @Test
    void shouldRejectNegativeDurations() {
        assertThatThrownBy(() -> additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(-1), Duration.ZERO, Duration.ZERO
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Estimated trip duration cannot be negative");
        assertThatThrownBy(() -> additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ZERO, Duration.ZERO, Duration.ofSeconds(-1)
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Boarding wait duration cannot be negative");
    }

    private void assertDurationSurcharge(Duration actualDuration, Money expectedSurcharge) {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), actualDuration, Duration.ZERO
        );
        assertThat(result.durationSurcharge()).isEqualTo(expectedSurcharge);
    }

    private void assertWaitFee(Duration waitDuration, Money expectedFee) {
        var result = additionalChargesPolicy.calculate(
                premiumTenKilometers, Duration.ofMinutes(20), Duration.ofMinutes(20), waitDuration
        );
        assertThat(result.boardingWaitFee()).isEqualTo(expectedFee);
    }
}
