package com.wallet.system.service.impl;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wallet.system.cache.AccountCache;
import com.wallet.system.dto.response.AccountResponse;
import com.wallet.system.dto.request.FundingRequest;
import com.wallet.system.dto.response.FundingResponse;
import com.wallet.system.dto.request.TransferRequest;
import com.wallet.system.dto.response.TransferResponse;
import com.wallet.system.exception.AccountNotFoundException;
import com.wallet.system.exception.InsufficientBalanceException;
import com.wallet.system.exception.SelfTransferException;
import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.WalletService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;
    private final AccountCache accountCache;

    private Cache<String, List<AccountResponse>> accountListCache;

    @PostConstruct
    void init() {
        this.accountListCache = Caffeine.newBuilder()
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .maximumSize(100)
                .build();
    }

    @Override
    @Transactional(timeout = 10)
    public TransferResponse transferFunds(TransferRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }

        Account fromAccount = getAuthenticatedUserAccount();

        if (fromAccount.getAccountNumber().equals(request.getToAccount())) {
            throw new SelfTransferException("Cannot transfer to your own account");
        }

        Account toAccount = accountCache.getByNumber(request.getToAccount())
                .or(() -> accountRepo.findByAccountNumber(request.getToAccount()))
                .orElseThrow(() -> new AccountNotFoundException(
                        "Destination account not found: " + request.getToAccount()));
        accountCache.putByNumber(toAccount.getAccountNumber(), toAccount);

        WalletBalance firstLockedWallet = lockWallet(firstLockAccount(fromAccount, toAccount));
        WalletBalance secondLockedWallet = lockWallet(secondLockAccount(fromAccount, toAccount));
        WalletBalance fromWallet = walletForAccount(firstLockedWallet, secondLockedWallet, fromAccount);
        WalletBalance toWallet = walletForAccount(firstLockedWallet, secondLockedWallet, toAccount);

        if (fromWallet.getAmount().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in account: " + fromAccount.getAccountNumber());
        }

        fromWallet.debit(request.getAmount());
        toWallet.credit(request.getAmount());

        walletBalanceRepo.save(fromWallet);
        walletBalanceRepo.save(toWallet);

        accountListCache.invalidate("list");

        return new TransferResponse(
                fromAccount.getAccountNumber(),
                fromWallet.getAmount(),
                toAccount.getAccountNumber(),
                toWallet.getAmount()
        );
    }

    @Override
    @Transactional(timeout = 10)
    public FundingResponse fundAccount(FundingRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Funding amount must be positive");
        }

        Account account = getAuthenticatedUserAccount();
        WalletBalance wallet = lockWallet(account);
        wallet.credit(request.getAmount());
        walletBalanceRepo.save(wallet);

        accountListCache.invalidate("list");
        return new FundingResponse(account.getAccountNumber(), wallet.getAmount());
    }

    @Override
    public List<AccountResponse> listAccounts() {
        List<AccountResponse> cached = accountListCache.getIfPresent("list");
        if (cached != null) {
            return cached;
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

        accountListCache.put("list", response);
        return response;
    }

    private Account getAuthenticatedUserAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("User not authenticated");
        }
        String email = authentication.getName();
        Account account = accountCache.getByEmail(email)
                .or(() -> accountRepo.findByUserEmail(email))
                .orElseThrow(() -> new AccountNotFoundException("No account found for authenticated user"));
        accountCache.putByEmail(email, account);
        return account;
    }

    private Account firstLockAccount(Account fromAccount, Account toAccount) {
        return fromAccount.getId() < toAccount.getId() ? fromAccount : toAccount;
    }

    private Account secondLockAccount(Account fromAccount, Account toAccount) {
        return fromAccount.getId() < toAccount.getId() ? toAccount : fromAccount;
    }

    private WalletBalance lockWallet(Account account) {
        return walletBalanceRepo.findByAccountId(account.getId())
                .orElseThrow(() -> new AccountNotFoundException(
                        "Wallet not found for account: " + account.getAccountNumber()));
    }

    private WalletBalance walletForAccount(
            WalletBalance firstWallet,
            WalletBalance secondWallet,
            Account account
    ) {
        if (firstWallet.getAccount().getId().equals(account.getId())) {
            return firstWallet;
        }
        return secondWallet;
    }
}
