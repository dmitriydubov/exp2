package com.example.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Monetary amount with fixed two-decimal precision and HALF_EVEN rounding.
 *
 * <p>Parsing refuses with ArithmeticException an amount wider than the 12 integer digits the store keeps
 * (NUMERIC(14, 2)) before scaling it, so a short exponent such as {@code 1E+20000000} costs no CPU or memory.
 */
public final class Money implements Comparable<Money> {

    private static final int SCALE = 2;
    private static final int MAX_INTEGER_DIGITS = 12;
    public static final Money ZERO = new Money(BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_EVEN));

    private final BigDecimal amount;

    private Money(BigDecimal amount) {
        this.amount = amount;
    }

    public static Money parse(String raw) {
        BigDecimal parsed = new BigDecimal(requireNonBlank(raw));
        if (parsed.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("scale exceeds two decimals");
        }
        if (parsed.precision() - parsed.scale() > MAX_INTEGER_DIGITS) {
            throw new ArithmeticException("amount exceeds " + MAX_INTEGER_DIGITS + " integer digits");
        }
        return ofDecimal(parsed);
    }

    private static String requireNonBlank(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("amount is null");
        }
        return raw.trim();
    }

    public static Money ofDecimal(BigDecimal value) {
        Objects.requireNonNull(value, "value");
        return new Money(value.setScale(SCALE, RoundingMode.HALF_EVEN));
    }

    public BigDecimal asBigDecimal() {
        return amount;
    }

    public Money add(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money subtract(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money multiply(long factor) {
        BigDecimal product = amount.multiply(BigDecimal.valueOf(factor));
        return new Money(product.setScale(SCALE, RoundingMode.HALF_EVEN));
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Money other && amount.equals(other.amount);
    }

    @Override
    public int hashCode() {
        return amount.hashCode();
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
