package com.sigea.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Bounds the failed logins of an account: {@code maxAttempts} failures inside the window block the
 * account, and a successful login resets the counter.
 *
 * <p>The state lives in memory, so it is lost when the application restarts: a documented
 * limitation of the MVP, where the accounts are few and the traffic is low.
 */
@Service
public class LoginAttemptService {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;

    @Autowired
    public LoginAttemptService(@Value("${sigea.auth.max-attempts:5}") int maxAttempts,
            @Value("${sigea.auth.attempt-window-seconds:900}") long windowSeconds) {
        this(maxAttempts, windowSeconds, Clock.systemUTC());
    }

    LoginAttemptService(int maxAttempts, long windowSeconds, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.window = Duration.ofSeconds(windowSeconds);
        this.clock = clock;
    }

    /** @return {@code true} when the account reached the maximum of failures inside the window */
    public boolean isBlocked(String key) {
        return failureCount(key) >= maxAttempts;
    }

    /** Registers a failed attempt of the account. */
    public void recordFailure(String key) {
        Deque<Instant> attempts = failures.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            attempts.addLast(clock.instant());
        }
    }

    /** Forgets the failures of the account, after a successful login. */
    public void reset(String key) {
        failures.remove(key);
    }

    /** @return the failures of the account that are still inside the window */
    public int failureCount(String key) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) {
            return 0;
        }
        Instant limit = clock.instant().minus(window);
        synchronized (attempts) {
            while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(limit)) {
                attempts.removeFirst();
            }
            return attempts.size();
        }
    }

}
