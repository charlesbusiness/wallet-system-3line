package com.wallet.system.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class UserDetailsCache {

    private final Cache<String, UserDetails> cache;

    public UserDetailsCache() {
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(10_000)
                .build();
    }

    public UserDetails get(String email) {
        return cache.getIfPresent(email);
    }

    public void put(String email, UserDetails userDetails) {
        cache.put(email, userDetails);
    }

    public void evict(String email) {
        cache.invalidate(email);
    }
}
