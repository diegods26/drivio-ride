package com.drivio.ride.domain;

import com.drivio.ride.domain.service.FareCalculator;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FareCalculatorTest {

    private final FareCalculator calculator = new FareCalculator(
            Money.brl("5.00"),
            Money.brl("2.50"),
            new BigDecimal("1.25")
    );

    @Test
    void shouldEstimateFareUsingTransparentStraightLineDistanceFactor() {
        RideRoute route = new RideRoute(
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5610, -46.6550)
        );

        var estimate = calculator.estimate(route);

        assertThat(estimate.fare().amount()).isGreaterThan(new BigDecimal("5.00"));
        assertThat(estimate.estimatedDistanceKm()).isGreaterThan(0.0);
        assertThat(estimate.method()).isEqualTo("STRAIGHT_LINE_FACTOR");
    }

    @Test
    void shouldUseServerOwnedPricePerKilometerForSelectedCategory() {
        RideRoute route = new RideRoute(
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5610, -46.6550)
        );

        var standard = calculator.estimate(route, RideCategory.STANDARD);
        var comfort = calculator.estimate(route, RideCategory.COMFORT);
        var premium = calculator.estimate(route, RideCategory.PREMIUM);

        assertThat(comfort.fare().amount()).isGreaterThan(standard.fare().amount());
        assertThat(premium.fare().amount()).isGreaterThan(comfort.fare().amount());
        assertThat(premium.method()).isEqualTo("CATEGORY_PRICE_STRAIGHT_LINE_FACTOR");
        assertThat(standard.fare().amount().scale()).isEqualTo(2);
        assertThat(comfort.fare().amount().scale()).isEqualTo(2);
        assertThat(premium.fare().amount().scale()).isEqualTo(2);
    }

    @Test
    void shouldApplyBaseFareForSameOriginAndDestination() {
        Coordinate point = new Coordinate(-23.5505, -46.6333);

        var estimate = calculator.estimate(new RideRoute(point, point));

        assertThat(estimate.fare()).isEqualTo(Money.brl("5.00"));
        assertThat(estimate.estimatedDistanceKm()).isZero();
    }
}
