package com.example.billing.application;

import com.example.billing.domain.PlanChange;
import com.example.billing.domain.PlanChangeQuote;
import com.example.billing.domain.SubscriptionPolicy;
import java.time.LocalDate;
import java.util.List;

/**
 * Answers a repeated plan change request with the stored change when the plan, seats and UTC date match.
 *
 * <p>A request without effectiveAt matches any stored date; a request with it matches only the stored UTC date.
 */
public final class PlanChangeReplay {

    private PlanChangeReplay() {
    }

    public static PlanChangeResult verify(PlanChange stored, PlanChangeTarget target) {
        PlanChangeQuote quote = stored.quote();
        LocalDate date = target.effectiveAt().map(SubscriptionPolicy::utcDate).orElse(quote.effectiveDate());
        List<Object> saved = List.of(quote.toPlanCode(), quote.toSeats(), quote.effectiveDate());
        List<Object> incoming = List.of(target.planCode(), target.seats(), date);
        if (!saved.equals(incoming)) {
            throw BillingException.conflict("IDEMPOTENCY_CONFLICT", stored.idempotencyKey());
        }
        return new PlanChangeResult(stored, true);
    }
}
