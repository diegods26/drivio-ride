package com.drivio.ride.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

public record Money(BigDecimal amount, Currency currency) {

    public Money {
        Objects.requireNonNull(amount, "Money amount is required");
        Objects.requireNonNull(currency, "Currency is required");
        if (amount.scale() > 8) {
            throw new IllegalArgumentException("Money amount has excessive precision");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money brl(String amount) {
        return new Money(new BigDecimal(amount), Currency.getInstance("BRL"));
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money multiply(BigDecimal factor) {
        Objects.requireNonNull(factor, "Factor is required");
        BigDecimal roundedAmount = amount.multiply(factor).setScale(2, RoundingMode.HALF_UP);
        return new Money(roundedAmount, currency);
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "Other money value is required");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currency mismatch");
        }
    }
}
