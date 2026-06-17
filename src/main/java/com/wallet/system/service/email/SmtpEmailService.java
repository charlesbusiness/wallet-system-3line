package com.wallet.system.service.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty("app.email.enabled")
@Slf4j
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final EmailProperties emailProperties;

    @Override
    public void sendAccountCreated(String to, Long accountNumber, String rawPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setFrom(emailProperties.getFrom());
            helper.setTo(to);
            helper.setSubject("Your Wallet Account Has Been Created");
            helper.setText(buildBody(accountNumber, rawPassword), true);
            mailSender.send(message);
            log.info("Account creation email sent to {} for account {}", to, accountNumber);
        } catch (MessagingException e) {
            log.error("Failed to send email to {} for account {}", to, accountNumber, e);
            throw new RuntimeException("Failed to send account creation email", e);
        }
    }

    private String buildBody(Long accountNumber, String rawPassword) {
        if (rawPassword != null) {
            return """
                    <html>
                    <body>
                        <h2>Welcome to Wallet System</h2>
                        <p>Your wallet account has been created successfully.</p>
                        <p><strong>Account Number:</strong> %d</p>
                        <p><strong>Password:</strong> %s</p>
                        <p>You can now use this account to send and receive transfers.</p>
                    </body>
                    </html>
                    """.formatted(accountNumber, rawPassword);
        }
        return """
                <html>
                <body>
                    <h2>Welcome to Wallet System</h2>
                    <p>Your wallet account has been created successfully.</p>
                    <p><strong>Account Number:</strong> %d</p>
                    <p>Use the password you registered with to log in.</p>
                    <p>You can now use this account to send and receive transfers.</p>
                </body>
                </html>
                """.formatted(accountNumber);
    }
}
