package com.wallet.system.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wallet.system.model.Account;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Component
public class AccountCache {

    private final Cache<String, Account> emailCache;
    private final Cache<Long, Account> numberCache;

    public AccountCache() {
        this.emailCache = Caffeine.newBuilder()
                .expireAfterWrite(1, TimeUnit.HOURS)
                .maximumSize(10_000)
                .build();
        this.numberCache = Caffeine.newBuilder()
                .expireAfterWrite(1, TimeUnit.HOURS)
                .maximumSize(10_000)
                .build();
    }

    public Optional<Account> getByEmail(String email) {
        return Optional.ofNullable(emailCache.getIfPresent(email));
    }

    public void putByEmail(String email, Account account) {
        emailCache.put(email, account);
    }

    public Optional<Account> getByNumber(Long accountNumber) {
        return Optional.ofNullable(numberCache.getIfPresent(accountNumber));
    }

    public void putByNumber(Long accountNumber, Account account) {
        numberCache.put(accountNumber, account);
    }
}
