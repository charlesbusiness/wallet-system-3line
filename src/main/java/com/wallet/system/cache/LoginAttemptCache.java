package com.wallet.system.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Component
public class LoginAttemptCache {

    private final Cache<String, Integer> cache;
    private final int maxAttempts;

    public LoginAttemptCache(
            @Value("${app.login.max-attempts:5}") int maxAttempts,
            @Value("${app.login.lockout-duration-minutes:15}") long lockoutDurationMinutes
    ) {
        this.maxAttempts = maxAttempts;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(lockoutDurationMinutes, TimeUnit.MINUTES)
                .maximumSize(100_000)
                .build();
    }

    public int incrementAndGet(String email) {
        return Optional.ofNullable(cache.getIfPresent(email))
                .map(count -> {
                    int next = count + 1;
                    cache.put(email, next);
                    return next;
                })
                .orElseGet(() -> {
                    cache.put(email, 1);
                    return 1;
                });
    }

    public int getAttemptCount(String email) {
        return Optional.ofNullable(cache.getIfPresent(email)).orElse(0);
    }

    public int getRemainingAttempts(String email) {
        int count = getAttemptCount(email);
        return Math.max(0, maxAttempts - count);
    }

    public void clear(String email) {
        cache.invalidate(email);
    }
}
