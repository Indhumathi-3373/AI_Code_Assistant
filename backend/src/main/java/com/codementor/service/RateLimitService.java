package com.codementor.service;

import com.codementor.config.AppProperties;
import com.codementor.exception.RateLimitExceededException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RateLimitService {
    private static final int CLEANUP_EVERY_N_CALLS = 200;

    private final AppProperties.RateLimit rateLimitProps;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger counter = new AtomicInteger();

    public RateLimitService(AppProperties properties) {
        this.rateLimitProps = properties.rateLimit();
    }

    public void checkAuthLimit(String clientKey) {
        enforce(
                "auth:" + clientKey,
                rateLimitProps.authMaxRequests(),
                rateLimitProps.authWindowSeconds(),
                "Too many authentication attempts. Please wait a minute and try again."
        );
    }

    public void checkChatLimit(Long userId) {
        enforce(
                "chat:" + userId,
                rateLimitProps.chatMaxRequests(),
                rateLimitProps.chatWindowSeconds(),
                "You are sending messages too quickly. Please wait a moment and try again."
        );
    }

    private void enforce(String key, int maxRequests, int windowSeconds, String message) {
        long now = Instant.now().getEpochSecond();
        long cutoff = now - Math.max(1, windowSeconds);

        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new RateLimitExceededException(message);
            }
            timestamps.addLast(now);
        }

        if (counter.incrementAndGet() % CLEANUP_EVERY_N_CALLS == 0) {
            cleanupStaleBuckets(now);
        }
    }

    private void cleanupStaleBuckets(long now) {
        long maxWindow = Math.max(rateLimitProps.authWindowSeconds(), rateLimitProps.chatWindowSeconds());
        long cutoff = now - Math.max(60, maxWindow);
        buckets.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst() <= cutoff) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }
}
