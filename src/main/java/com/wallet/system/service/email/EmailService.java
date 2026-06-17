package com.wallet.system.service.email;

public interface EmailService {
    void sendAccountCreated(String to, Long accountNumber, String rawPassword);
}
