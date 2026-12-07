package com.example.billing.acceptance;

import io.cucumber.java.Before;
import java.time.Clock;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Truncates relational tables and resets the service clock between scenarios so sequential runs remain isolated.
 */
public class AcceptanceStateHook {

    private final JdbcClient jdbc;
    private final MutableClock clock;

    public AcceptanceStateHook(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = (MutableClock) clock;
    }

    @Before
    public void cleanDatabase() {
        jdbc.sql("DELETE FROM plan_changes").update();
        jdbc.sql("DELETE FROM credit_entries").update();
        jdbc.sql("DELETE FROM invoice_lines").update();
        jdbc.sql("DELETE FROM invoices").update();
        jdbc.sql("DELETE FROM usage_records").update();
        jdbc.sql("DELETE FROM subscriptions").update();
        jdbc.sql("DELETE FROM accounts").update();
        jdbc.sql("DELETE FROM plans").update();
        jdbc.sql("DELETE FROM audit_events").update();
        clock.set(MutableClock.DEFAULT);
    }
}
