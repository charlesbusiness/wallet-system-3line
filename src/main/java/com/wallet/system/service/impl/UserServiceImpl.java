package com.wallet.system.service.impl;

import com.wallet.system.dto.CreateUserRequest;
import com.wallet.system.dto.CreateUserResponse;
import com.wallet.system.exception.DuplicateResourceException;
import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.service.UserService;
import com.wallet.system.service.event.AccountCreationEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepo userRepo;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public CreateUserResponse createUser(CreateUserRequest request) {
        String email = request.getEmail();
        String phoneNumber = request.getPhoneNumber();
        String firstName = request.getFirstName();
        String lastName = request.getLastName();
        String password = request.getPassword();

        if (userRepo.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already exists: " + email);
        }

        String encodedPassword = passwordEncoder.encode(password);
        User user = new User(email, phoneNumber, firstName, lastName, encodedPassword);
        user = userRepo.save(user);

        eventPublisher.publishEvent(new AccountCreationEvent(user.getId(), user.getEmail()));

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
}
