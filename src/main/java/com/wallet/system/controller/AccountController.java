package com.wallet.system.controller;

import com.wallet.system.dto.AccountResponse;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AccountController {

    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<AccountResponse>>> listAccounts() {
        List<Account> accounts = accountRepo.findByUserStatus(UserStatus.ACTIVE);

        List<AccountResponse> response = accounts.stream()
                .map(account -> {
                    User user = account.getUser();
                    String holder = (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
                    BigDecimal balance = walletBalanceRepo.findByAccount(account)
                            .map(WalletBalance::getAmount)
                            .orElse(null);
                    return new AccountResponse(account.getAccountNumber(), holder, balance);
                })
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Accounts retrieved successfully", response));
    }
}
