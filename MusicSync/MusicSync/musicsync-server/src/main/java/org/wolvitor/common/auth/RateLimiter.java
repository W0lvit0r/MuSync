package org.wolvitor.common.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small in-memory sliding-window limiter for the public auth endpoints
 * (login, password reset). Keys are scoped by the caller, e.g.
 * {@code "login:" + userName}. Good enough for a single server instance;
 * a multi-instance deployment would need a shared store instead.
 */
@Component
public class RateLimiter {

    // Above this many tracked keys, expired ones are swept on the next call,
    // so random keys from an attacker can't grow the map without bound.
    private static final int SWEEP_THRESHOLD = 10_000;

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** True if {@code key} has had fewer than {@code max} hits within {@code window}. Does not record a hit. */
    public boolean isAllowed(String key, int max, Duration window) {
        long now = clock.millis();
        Deque<Long> times = hits.get(key);
        if (times == null) {
            return true;
        }
        synchronized (times) {
            prune(times, now - window.toMillis());
            return times.size() < max;
        }
    }

    /** Records a hit and returns whether it was within the limit. */
    public boolean tryAcquire(String key, int max, Duration window) {
        long now = clock.millis();
        if (hits.size() > SWEEP_THRESHOLD) {
            sweep(now - window.toMillis());
        }
        Deque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            prune(times, now - window.toMillis());
            if (times.size() >= max) {
                return false;
            }
            times.addLast(now);
            return true;
        }
    }

    /** Records a hit without checking the limit (e.g. a failed login). */
    public void record(String key) {
        Deque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            times.addLast(clock.millis());
        }
    }

    /** Forgets all hits for {@code key} (e.g. after a successful login). */
    public void reset(String key) {
        hits.remove(key);
    }

    private static void prune(Deque<Long> times, long cutoff) {
        while (!times.isEmpty() && times.peekFirst() < cutoff) {
            times.removeFirst();
        }
    }

    private void sweep(long cutoff) {
        hits.entrySet().removeIf(entry -> {
            Deque<Long> times = entry.getValue();
            synchronized (times) {
                prune(times, cutoff);
                return times.isEmpty();
            }
        });
    }
}
