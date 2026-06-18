package com.wallet.system.service.event;

import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.service.AccountProvisioningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class AccountCreationEventListener {

    private final UserRepo userRepo;
    private final AccountProvisioningService accountProvisioningService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleAccountCreation(AccountCreationEvent event) {
        Long userId = event.getUserId();
        log.info("Starting account generation for user {}", userId);

        try {
            accountProvisioningService.provision(userId, event.getEmail(), event.getRawPassword());
            log.info("Account generated for user {}", userId);
        } catch (Exception e) {
            log.error("Account generation failed for user {}: {}", userId, e.getMessage(), e);
            markFailed(userId);
        }
    }

    private void markFailed(Long userId) {
        userRepo.findById(userId).ifPresent(user -> {
            user.fail();
            userRepo.save(user);
        });
    }
}
