package org.wolvitor.common.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    };
    private final RateLimiter limiter = new RateLimiter(clock);
    private final Duration window = Duration.ofMinutes(1);

    @Test
    void allowsUpToTheLimitWithinTheWindow() {
        assertThat(limiter.tryAcquire("k", 2, window)).isTrue();
        assertThat(limiter.tryAcquire("k", 2, window)).isTrue();
        assertThat(limiter.tryAcquire("k", 2, window)).isFalse();
    }

    @Test
    void allowsAgainOnceTheWindowHasPassed() {
        limiter.tryAcquire("k", 1, window);
        assertThat(limiter.tryAcquire("k", 1, window)).isFalse();

        now.addAndGet(window.toMillis() + 1);

        assertThat(limiter.tryAcquire("k", 1, window)).isTrue();
    }

    @Test
    void keysAreIndependent() {
        limiter.tryAcquire("a", 1, window);

        assertThat(limiter.tryAcquire("b", 1, window)).isTrue();
    }

    @Test
    void recordedFailuresCountAndResetClearsThem() {
        limiter.record("login:roe");
        limiter.record("login:roe");
        assertThat(limiter.isAllowed("login:roe", 2, window)).isFalse();

        limiter.reset("login:roe");

        assertThat(limiter.isAllowed("login:roe", 2, window)).isTrue();
    }
}
