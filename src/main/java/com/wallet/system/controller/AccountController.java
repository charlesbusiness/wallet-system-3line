package com.wallet.system.controller;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wallet.system.dto.AccountResponse;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AccountController {

    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;

    private Cache<String, List<AccountResponse>> responseCache;

    @PostConstruct
    void init() {
        this.responseCache = Caffeine.newBuilder()
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .maximumSize(100)
                .build();
    }

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<AccountResponse>>> listAccounts() {
        List<AccountResponse> cached = responseCache.getIfPresent("list");
        if (cached != null) {
            return ResponseEntity.ok(ApiResponse.success("Accounts retrieved successfully", cached));
        }

        List<Account> accounts = accountRepo.findByUserStatus(UserStatus.ACTIVE);

        List<WalletBalance> wallets = walletBalanceRepo.findByAccountIn(accounts);

        Map<Long, BigDecimal> balanceMap = wallets.stream()
                .collect(Collectors.toMap(wb -> wb.getAccount().getId(), WalletBalance::getAmount));

        List<AccountResponse> response = accounts.stream()
                .map(account -> {
                    User user = account.getUser();
                    String holder = (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
                    BigDecimal balance = balanceMap.get(account.getId());
                    return new AccountResponse(account.getAccountNumber(), holder, balance);
                })
                .toList();

        responseCache.put("list", response);
        return ResponseEntity.ok(ApiResponse.success("Accounts retrieved successfully", response));
    }
}
