package com.wallet.system.service.impl;

import com.wallet.system.dto.request.CreateUserRequest;
import com.wallet.system.dto.response.CreateUserResponse;
import com.wallet.system.exception.DuplicateResourceException;
import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.service.UserService;
import com.wallet.system.service.event.AccountCreationEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String PASSWORD_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int PASSWORD_LENGTH = 12;

    private final UserRepo userRepo;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.password.default-expiry-days:7}")
    private int defaultExpiryDays;

    @Override
    @Transactional
    public CreateUserResponse createUser(CreateUserRequest request) {
        String email = request.getEmail();
        String phoneNumber = request.getPhoneNumber();
        String firstName = request.getFirstName();
        String lastName = request.getLastName();

        if (userRepo.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already exists: " + email);
        }
        if (userRepo.existsByPhoneNumber(phoneNumber)) {
            throw new DuplicateResourceException("Phone number already exists: " + phoneNumber);
        }

        String rawPassword = generatePassword();
        String encodedPassword = passwordEncoder.encode(rawPassword);
        User user = new User(email, phoneNumber, firstName, lastName, encodedPassword);
        user.initExpiry(defaultExpiryDays);
        user = userRepo.save(user);

        eventPublisher.publishEvent(new AccountCreationEvent(user.getId(), user.getEmail(), rawPassword));

        return new CreateUserResponse(
                user.getId(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getFirstName(),
                user.getLastName(),
                user.getStatus(),
                null,
                null
        );
    }

    public static String generatePassword() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(PASSWORD_LENGTH);
        for (int i = 0; i < PASSWORD_LENGTH; i++) {
            sb.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
