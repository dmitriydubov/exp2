package com.example.billing.domain;

/**
 * Rules for spending and topping up the non-negative credit balance of an organization.
 */
public final class CreditPolicy {

    private CreditPolicy() {
    }

    /** Credit spent on an amount: the whole amount when the balance covers it, otherwise the whole balance. */
    public static Money applicable(Money balance, Money amount) {
        return Money.ofDecimal(balance.asBigDecimal().min(amount.asBigDecimal()));
    }

    /** The amount itself when it is positive, otherwise zero. */
    public static Money positivePart(Money amount) {
        return amount.isPositive() ? amount : Money.ZERO;
    }

    /** Balance after a movement: credit applied to an invoice lowers it, every other movement raises it. */
    public static Money balanceAfter(Money balance, CreditEntryType type, Money amount) {
        return type == CreditEntryType.INVOICE_APPLIED ? balance.subtract(amount) : balance.add(amount);
    }
}
