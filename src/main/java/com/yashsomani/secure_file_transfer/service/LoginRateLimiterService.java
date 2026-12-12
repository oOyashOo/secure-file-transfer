package com.yashsomani.secure_file_transfer.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window rate limiter for authentication attempts to mitigate brute-force attacks.
 */
@Service
public class LoginRateLimiterService {

    private static final long WINDOW_SECONDS = 60L;

    private final int maxAttemptsPerMinute;
    private final Map<String, Deque<Instant>> attemptsByKey = new ConcurrentHashMap<>();

    public LoginRateLimiterService(
            @Value("${app.security.login-rate-limit-per-minute:15}") int maxAttemptsPerMinute) {
        this.maxAttemptsPerMinute = Math.max(3, maxAttemptsPerMinute);
    }

    public boolean isRateLimited(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        Deque<Instant> timestamps = attemptsByKey.get(key);
        if (timestamps == null) {
            return false;
        }
        Instant cutoff = Instant.now().minusSeconds(WINDOW_SECONDS);
        synchronized (timestamps) {
            pruneOld(timestamps, cutoff);
            return timestamps.size() >= maxAttemptsPerMinute;
        }
    }

    public void recordAttempt(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        Deque<Instant> timestamps = attemptsByKey.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(WINDOW_SECONDS);
        synchronized (timestamps) {
            pruneOld(timestamps, cutoff);
            timestamps.addLast(now);
        }
    }

    public void resetAttempts(String key) {
        if (key != null) {
            attemptsByKey.remove(key);
        }
    }

    private void pruneOld(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
            timestamps.pollFirst();
        }
    }
}
