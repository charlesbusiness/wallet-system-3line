package com.wallet.system.service;

import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.email.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountRetryService {

    private static final int MAX_RETRIES = 3;

    private final UserRepo userRepo;
    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;
    private final AccountNumberGenerator accountNumberGenerator;
    private final EmailService emailService;

    @Scheduled(fixedRateString = "${app.account.retry.interval:60000}")
    @Transactional
    public void retryFailedAccounts() {
        List<User> failedUsers = userRepo.findByStatusAndRetryCountLessThan(
                UserStatus.FAILED, MAX_RETRIES);

        if (failedUsers.isEmpty()) {
            return;
        }

        log.info("Retrying account generation for {} failed users", failedUsers.size());

        for (User user : failedUsers) {
            try {
                Long accountNumber = accountNumberGenerator.generate();
                Account account = new Account(accountNumber, user);
                account = accountRepo.save(account);

                WalletBalance walletBalance = new WalletBalance(account);
                walletBalanceRepo.save(walletBalance);

                user.setStatus(UserStatus.ACTIVE);
                user.setRetryCount(0);
                user.setLastRetryAt(null);
                userRepo.save(user);

                emailService.sendAccountCreated(user.getEmail(), accountNumber);
                log.info("Retry succeeded for user {} with account {}", user.getId(), accountNumber);
            } catch (Exception e) {
                int retryCount = user.getRetryCount() == null ? 0 : user.getRetryCount();
                user.setRetryCount(retryCount + 1);
                user.setLastRetryAt(LocalDateTime.now());
                if (user.getRetryCount() >= MAX_RETRIES) {
                    log.warn("User {} exhausted retries. Account generation permanently failed.", user.getId());
                }
                userRepo.save(user);
            }
        }
    }
}
