package test.java.com.campus.waitlist;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Test clock that can be moved forward, so expiry and auto-release can be tested without sleeping. */
final class MutableClock extends Clock {
    private Instant now;

    MutableClock(String isoInstant) { this.now = Instant.parse(isoInstant); }

    void advance(Duration d) { now = now.plus(d); }

    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
}
