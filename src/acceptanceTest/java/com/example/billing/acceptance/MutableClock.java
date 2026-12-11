package com.example.billing.acceptance;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * UTC service clock that acceptance scenarios set and move; reset to {@link #DEFAULT} before every scenario.
 */
public final class MutableClock extends Clock {

    static final Instant DEFAULT = Instant.parse("2027-03-10T08:00:00Z");

    private volatile Instant now = DEFAULT;

    void set(Instant next) {
        now = next;
    }

    void advance(Duration step) {
        now = now.plus(step);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
