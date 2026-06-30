package ch.fokusflow.auth.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ST-07: simple in-memory per-IP rate limiter for login attempts.
 * Blocks an IP after MAX_ATTEMPTS within a 60-second window.
 */
@Component
public class LoginRateLimiter {

    public static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_MILLIS = 60_000;

    private record Window(AtomicInteger count, long startMs) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public boolean isBlocked(String key) {
        Window w = windows.get(key);
        if (w == null) return false;
        if (System.currentTimeMillis() - w.startMs > WINDOW_MILLIS) {
            windows.remove(key);
            return false;
        }
        return w.count.get() >= MAX_ATTEMPTS;
    }

    public void recordAttempt(String key) {
        long now = System.currentTimeMillis();
        windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.startMs > WINDOW_MILLIS) {
                return new Window(new AtomicInteger(1), now);
            }
            existing.count.incrementAndGet();
            return existing;
        });
    }

    public void reset(String key) {
        windows.remove(key);
    }
}
