package com.wallet.system.service;

import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.repo.UserRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountRetryService {

    private static final int MAX_RETRIES = 3;

    private final UserRepo userRepo;
    private final AccountProvisioningService accountProvisioningService;

    @Scheduled(fixedRateString = "${app.account.retry.interval:60000}")
    public void retryFailedAccounts() {
        List<User> failedUsers = userRepo.findByStatusAndRetryCountLessThan(
                UserStatus.FAILED, MAX_RETRIES);

        if (failedUsers.isEmpty()) {
            return;
        }

        log.info("Retrying account generation for {} failed users", failedUsers.size());

        for (User user : failedUsers) {
            try {
                accountProvisioningService.provision(user.getId(), user.getEmail(), null);
                log.info("Retry succeeded for user {}", user.getId());
            } catch (Exception e) {
                user.recordRetry();
                if (user.getRetryCount() >= MAX_RETRIES) {
                    log.warn("User {} exhausted retries. Account generation permanently failed.", user.getId());
                }
                userRepo.save(user);
            }
        }
    }
}
