package com.wallet.system.service.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnMissingBean(EmailService.class)
@Slf4j
public class LoggingEmailService implements EmailService {

    @Override
    public void sendAccountCreated(String to, Long accountNumber) {
        log.info("===== EMAIL NOTIFICATION =====");
        log.info("To: {}", to);
        log.info("Subject: Your Wallet Account Has Been Created");
        log.info("Body: Your account {} is now active and ready for transfers.", accountNumber);
        log.info("==============================");
    }
}
