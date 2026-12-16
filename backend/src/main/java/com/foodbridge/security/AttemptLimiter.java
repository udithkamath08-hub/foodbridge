package com.foodbridge.security;

import com.foodbridge.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window failure limiter used to throttle brute-force attempts on
 * sign-in and on the 4-digit handover PIN. Keys are caller-defined (e.g. "login:email|ip").
 * For multi-instance production deployments, replace with a shared store such as Redis.
 */
@Component
public class AttemptLimiter {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void assertNotBlocked(String key, int maxFailures, Duration window, String message) {
        Deque<Instant> deque = failures.get(key);
        if (deque == null) return;
        synchronized (deque) {
            prune(deque, window);
            if (deque.size() >= maxFailures) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
            }
        }
    }

    public void recordFailure(String key, Duration window) {
        if (failures.size() > 20_000) {
            failures.entrySet().removeIf(e -> e.getValue().isEmpty());
        }
        Deque<Instant> deque = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            prune(deque, window);
            deque.addLast(Instant.now());
        }
    }

    public void reset(String key) {
        failures.remove(key);
    }

    private void prune(Deque<Instant> deque, Duration window) {
        Instant cutoff = Instant.now().minus(window);
        while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
            deque.pollFirst();
        }
    }
}
