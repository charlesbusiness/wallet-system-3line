package com.wallet.system.service;

import com.wallet.system.repo.AccountRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class AccountNumberGenerator {

    private static final long MIN_ACCOUNT_NUMBER = 1_000_000_000L;
    private static final long ACCOUNT_NUMBER_RANGE = 9_000_000_000L;
    private static final int MAX_GENERATION_ATTEMPTS = 20;

    private final AccountRepo accountRepo;
    private final SecureRandom secureRandom = new SecureRandom();

    public Long generate() {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            long candidate = MIN_ACCOUNT_NUMBER + secureRandom.nextLong(ACCOUNT_NUMBER_RANGE);
            if (!accountRepo.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }

        throw new IllegalStateException("Unable to generate a unique account number");
    }
}
