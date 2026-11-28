package com.lifeos.identity.security;

import com.lifeos.shared.web.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * In-memory sliding-window rate limiter for authentication endpoints.
 */
@Component
public class AuthRateLimiter {

    private static final int DEFAULT_MAX_FAILURES = 10;
    private static final Duration DEFAULT_WINDOW = Duration.ofMinutes(15);

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> failuresByKey = new ConcurrentHashMap<>();

    @Autowired
    public AuthRateLimiter() {
        this(DEFAULT_MAX_FAILURES, DEFAULT_WINDOW, Clock.systemUTC());
    }

    public AuthRateLimiter(int maxFailures, Duration window, Clock clock) {
        this.maxFailures = maxFailures;
        this.window = window;
        this.clock = clock;
    }

    public void checkAllowed(String key) {
        Deque<Instant> timestamps = failuresByKey.get(key);
        if (timestamps == null) {
            return;
        }
        Instant cutoff = clock.instant().minus(window);
        synchronized (timestamps) {
            pruneOld(timestamps, cutoff);
            if (timestamps.size() >= maxFailures) {
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Too many authentication attempts. Please wait before trying again."
                );
            }
        }
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        Deque<Instant> timestamps = failuresByKey.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            pruneOld(timestamps, cutoff);
            timestamps.addLast(now);
        }
    }

    public void reset(String key) {
        failuresByKey.remove(key);
    }

    private static void pruneOld(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
            timestamps.removeFirst();
        }
    }
}
