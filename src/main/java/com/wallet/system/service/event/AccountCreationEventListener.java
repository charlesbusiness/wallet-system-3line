package com.wallet.system.service.event;

import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.AccountNumberGenerator;
import com.wallet.system.service.email.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class AccountCreationEventListener {

    private final UserRepo userRepo;
    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;
    private final AccountNumberGenerator accountNumberGenerator;
    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleAccountCreation(AccountCreationEvent event) {
        Long userId = event.getUserId();
        log.info("Starting account generation for user {}", userId);

        User user = userRepo.findById(userId).orElse(null);
        if (user == null) {
            log.error("User {} not found for account generation", userId);
            return;
        }

        try {
            Long accountNumber = accountNumberGenerator.generate();
            Account account = new Account(accountNumber, user);
            account = accountRepo.save(account);

            WalletBalance walletBalance = new WalletBalance(account);
            walletBalanceRepo.save(walletBalance);

            user.activate();
            userRepo.save(user);

            emailService.sendAccountCreated(event.getEmail(), accountNumber, event.getRawPassword());
            log.info("Account {} generated for user {}", accountNumber, userId);
        } catch (Exception e) {
            log.error("Account generation failed for user {}: {}", userId, e.getMessage(), e);
            markFailed(user);
        }
    }

    private void markFailed(User user) {
        user.fail();
        userRepo.save(user);
    }
}
