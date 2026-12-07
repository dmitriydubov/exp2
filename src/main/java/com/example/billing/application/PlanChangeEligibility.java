package com.example.billing.application;

import com.example.billing.domain.Account;
import com.example.billing.domain.AccountStatus;
import com.example.billing.domain.Invoice;
import com.example.billing.domain.Plan;
import com.example.billing.domain.ProrationRequest;
import com.example.billing.domain.Subscription;
import com.example.billing.domain.SubscriptionStatus;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Refuses a plan change that breaks a business rule, checking the rules in a fixed order and failing on the first.
 *
 * <p>Order: subscription ACTIVE, organization not SUSPENDED, target plan active unless it is the current plan, same
 * billing cycle, plan or seats actually change, effective date inside the current period, no OPEN invoice of the
 * subscription, usage of the period not above the new quota.
 */
public class PlanChangeEligibility {

    private final InvoiceRepository invoices;
    private final UsageService usage;

    public PlanChangeEligibility(InvoiceRepository invoices, UsageService usage) {
        this.invoices = invoices;
        this.usage = usage;
    }

    public void verify(ProrationRequest request, Account account) {
        requireActiveSubscription(request.subscription());
        requireActiveAccount(account);
        requireAvailablePlan(request);
        requireSameCycle(request);
        requireEffectiveChange(request);
        requireWithinPeriod(request);
        requireNoOpenInvoice(request.subscription());
        requireQuotaFits(request);
    }

    private static void requireActiveSubscription(Subscription subscription) {
        if (subscription.status() != SubscriptionStatus.ACTIVE) {
            throw BillingException.unprocessable("SUBSCRIPTION_NOT_ACTIVE", subscription.status().name());
        }
    }

    private static void requireActiveAccount(Account account) {
        if (account.status() == AccountStatus.SUSPENDED) {
            throw BillingException.unprocessable("ACCOUNT_SUSPENDED", account.id());
        }
    }

    private static void requireAvailablePlan(ProrationRequest request) {
        Plan target = request.targetPlan();
        if (!target.active() && !target.code().equals(request.subscription().planCode())) {
            throw BillingException.unprocessable("PLAN_INACTIVE", target.code());
        }
    }

    private static void requireSameCycle(ProrationRequest request) {
        if (request.targetPlan().cycle() != request.currentPlan().cycle()) {
            throw BillingException.unprocessable("CYCLE_CHANGE_NOT_SUPPORTED",
                    request.currentPlan().cycle() + "->" + request.targetPlan().cycle());
        }
    }

    private static void requireEffectiveChange(ProrationRequest request) {
        Subscription subscription = request.subscription();
        if (request.targetPlan().code().equals(subscription.planCode()) && request.targetSeats() == subscription.seats()) {
            throw BillingException.unprocessable("NO_EFFECTIVE_CHANGE", subscription.id());
        }
    }

    private static void requireWithinPeriod(ProrationRequest request) {
        LocalDate date = request.effectiveDate();
        Subscription subscription = request.subscription();
        if (date.isBefore(subscription.periodStart()) || !date.isBefore(subscription.periodEnd())) {
            throw BillingException.unprocessable("CHANGE_OUTSIDE_PERIOD", date.toString());
        }
    }

    private void requireNoOpenInvoice(Subscription subscription) {
        Optional<Invoice> open = invoices.findFirstOpenBySubscription(subscription.id());
        if (open.isPresent()) {
            throw BillingException.unprocessable("UNPAID_INVOICE_EXISTS", open.get().id());
        }
    }

    private void requireQuotaFits(ProrationRequest request) {
        Subscription subscription = request.subscription();
        long used = usage.sumUsedUnits(subscription.id(), subscription.periodStart(), subscription.periodEnd());
        long quota = Math.multiplyExact(request.targetPlan().includedUnits(), request.targetSeats());
        if (used > quota) {
            throw BillingException.unprocessable("QUOTA_ALREADY_EXCEEDED", String.valueOf(used));
        }
    }
}
