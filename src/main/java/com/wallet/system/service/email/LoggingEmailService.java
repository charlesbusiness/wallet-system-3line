package com.wallet.system.service.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class LoggingEmailService implements EmailService {

    @Override
    public void sendAccountCreated(String to, Long accountNumber, String rawPassword) {
        log.info("===== EMAIL EVENT =====");
        log.info("type=account_created | to={} | account={} | password={}", to, accountNumber, rawPassword);
    }
}
