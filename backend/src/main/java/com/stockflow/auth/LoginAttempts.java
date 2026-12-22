package com.stockflow.auth;

import com.stockflow.shared.web.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Slows down password guessing. Failures are counted per email and client address, so an attacker
 * elsewhere cannot lock the real owner out. Kept in memory: enough for one API instance.
 */
class LoginAttempts {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant expiresAt) {
    }

    private final Map<String, Failures> failures = new HashMap<>();
    private final Clock clock;

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /**
     * Counts an attempt as failed until {@link #succeeded} says otherwise. Counting first keeps
     * many simultaneous requests from all getting in before the first failure is known.
     */
    synchronized void begin(String key) {
        Instant now = clock.instant();
        // Also keeps the map from growing with addresses that never come back.
        failures.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
        Failures current = failures.get(key);
        if (current != null && current.count() >= MAX_FAILURES) {
            throw new TooManyAttemptsException(Duration.between(now, current.expiresAt()));
        }
        failures.put(key, new Failures(current == null ? 1 : current.count() + 1, now.plus(WINDOW)));
    }

    synchronized void succeeded(String key) {
        failures.remove(key);
    }
}
