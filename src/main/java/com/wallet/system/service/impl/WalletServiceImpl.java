package com.wallet.system.service.impl;

import com.wallet.system.cache.AccountCache;
import com.wallet.system.dto.TransferRequest;
import com.wallet.system.dto.TransferResponse;
import com.wallet.system.exception.AccountNotFoundException;
import com.wallet.system.exception.InsufficientBalanceException;
import com.wallet.system.model.Account;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;
    private final AccountCache accountCache;

    @Override
    @Transactional
    public TransferResponse transferFunds(TransferRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }

        Account fromAccount = getAuthenticatedUserAccount();

        if (fromAccount.getAccountNumber().equals(request.getToAccount())) {
            throw new IllegalArgumentException("Cannot transfer to your own account");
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

        return new TransferResponse(
                fromAccount.getAccountNumber(),
                fromWallet.getAmount(),
                toAccount.getAccountNumber(),
                toWallet.getAmount()
        );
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
