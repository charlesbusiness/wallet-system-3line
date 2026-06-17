package com.wallet.system.service.impl;

import com.wallet.system.dto.LoginRequest;
import com.wallet.system.dto.LoginResponse;
import com.wallet.system.exception.AccountLockedException;
import com.wallet.system.exception.InvalidLoginException;
import com.wallet.system.model.User;
import com.wallet.system.model.UserStatus;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.security.JwtTokenProvider;
import com.wallet.system.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepo userRepo;

    @Value("${app.login.max-attempts:5}")
    private int maxLoginAttempts;

    @Value("${app.login.lockout-duration-minutes:15}")
    private long lockoutDurationMinutes;

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userRepo.findByEmail(request.getEmail()).orElse(null);

        if (user == null) {
            throw new InvalidLoginException(maxLoginAttempts);
        }

        checkLockout(user);

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        } catch (BadCredentialsException e) {
            handleFailedLogin(user);
        }

        user.activate();
        userRepo.save(user);

        String token = jwtTokenProvider.generateToken(user.getEmail());
        return new LoginResponse(token, user.getEmail(), user.getFirstName(), user.getLastName());
    }

    private void checkLockout(User user) {
        if (user.getStatus() == UserStatus.FAILED && user.getLastRetryAt() != null) {
            LocalDateTime lockoutEnd = user.getLastRetryAt().plusMinutes(lockoutDurationMinutes);
            if (LocalDateTime.now().isBefore(lockoutEnd)) {
                long remaining = Duration.between(LocalDateTime.now(), lockoutEnd).toMinutes();
                throw new AccountLockedException(Math.max(1, remaining));
            }
            user.activate();
            userRepo.save(user);
        }
    }

    private void handleFailedLogin(User user) {
        int nextCount = user.getRetryCount() + 1;

        if (nextCount >= maxLoginAttempts) {
            user.fail();
            userRepo.save(user);
            throw new AccountLockedException(lockoutDurationMinutes);
        } else {
            user.recordRetry();
            userRepo.save(user);
            throw new InvalidLoginException(maxLoginAttempts - nextCount);
        }
    }
}
