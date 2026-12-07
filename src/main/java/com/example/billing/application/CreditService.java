package com.example.billing.application;

import com.example.billing.domain.Account;
import com.example.billing.domain.AccountStatus;
import com.example.billing.domain.CreditEntry;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grants credit to an organization idempotently by (accountId, idempotencyKey) and lists its credit journal.
 *
 * <p>Refusals go in the order: invalid field, unknown organization, idempotent replay, suspended organization. The
 * organization row stays locked from the key lookup to the commit, so concurrent grants with one key see each other.
 */
public class CreditService {

    private final AccountService accounts;
    private final CreditEntryRepository entries;
    private final CreditLedger ledger;

    public CreditService(AccountService accounts, CreditEntryRepository entries, CreditLedger ledger) {
        this.accounts = accounts;
        this.entries = entries;
        this.ledger = ledger;
    }

    @Transactional
    public CreditGrantResult grant(GrantCreditCommand cmd) {
        CreditGrant grant = CreditInput.grant(cmd);
        Account account = accounts.lockExisting(cmd.accountId());
        Optional<CreditEntry> existing = entries.findByIdempotencyKey(account.id(), grant.idempotencyKey());
        if (existing.isPresent()) {
            return replay(existing.get(), grant);
        }
        if (account.status() != AccountStatus.ACTIVE) {
            throw BillingException.unprocessable("ACCOUNT_SUSPENDED", account.id());
        }
        return new CreditGrantResult(ledger.grant(account.id(), grant), false);
    }

    public List<CreditEntry> history(String rawAccountId) {
        return entries.findByOwner(accounts.findExisting(rawAccountId).id());
    }

    private static CreditGrantResult replay(CreditEntry stored, CreditGrant grant) {
        List<Object> saved = List.of(stored.amount(), stored.reason());
        List<Object> incoming = List.of(grant.amount(), grant.reason());
        if (!saved.equals(incoming)) {
            throw BillingException.conflict("IDEMPOTENCY_CONFLICT", grant.idempotencyKey());
        }
        return new CreditGrantResult(stored, true);
    }
}
