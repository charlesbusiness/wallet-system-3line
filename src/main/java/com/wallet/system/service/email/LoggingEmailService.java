package com.wallet.system.service.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class LoggingEmailService implements EmailService {

    @Override
    public void sendAccountCreated(String to, Long accountNumber, String rawPassword) {
        log.info("===== EMAIL NOTIFICATION =====");
        log.info("To: {}", to);
        log.info("Subject: Your Wallet Account Has Been Created");
        if (rawPassword != null) {
            log.info("Body: Your account {} is now active. Use password: {} to log in.", accountNumber, rawPassword);
        } else {
            log.info("Body: Your account {} is now active. Use the password you registered with to log in.", accountNumber);
        }
        log.info("==============================");
    }
}
