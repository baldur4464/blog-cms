package de.patrick.schmidt.blogcms.setup;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class SetupAttemptLimiterTest {

    /** Verstellbare Uhr für Zeitfenster. */
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void blocksAfterTenFailuresPerMinuteAndClient() {
        MutableClock clock = new MutableClock();
        SetupAttemptLimiter limiter = new SetupAttemptLimiter(clock);

        for (int i = 0; i < SetupAttemptLimiter.MAX_FAILURES; i++) {
            assertThat(limiter.retryAfterSeconds("1.2.3.4")).isZero();
            limiter.recordFailure("1.2.3.4");
        }
        assertThat(limiter.retryAfterSeconds("1.2.3.4")).isEqualTo(60);
        assertThat(limiter.retryAfterSeconds("5.6.7.8")).isZero();

        clock.now = clock.now.plusSeconds(45);
        assertThat(limiter.retryAfterSeconds("1.2.3.4")).isEqualTo(15);

        clock.now = clock.now.plus(Duration.ofSeconds(15));
        assertThat(limiter.retryAfterSeconds("1.2.3.4")).isZero();
        limiter.recordFailure("1.2.3.4");
        assertThat(limiter.retryAfterSeconds("1.2.3.4")).isZero();
    }

    @Test
    void tokenComparison() {
        assertThat(SetupService.matches("abc", "abc")).isTrue();
        assertThat(SetupService.matches("abc", " abc\n")).isTrue();
        assertThat(SetupService.matches("abc", "abd")).isFalse();
        assertThat(SetupService.matches("abc", "abcd")).isFalse();
        assertThat(SetupService.matches(null, "abc")).isFalse();
        assertThat(SetupService.matches("abc", null)).isFalse();
    }
}
