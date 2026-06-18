package com.wallet.system.service.impl;

import com.wallet.system.cache.LoginAttemptCache;
import com.wallet.system.cache.UserDetailsCache;
import com.wallet.system.dto.request.ChangePasswordRequest;
import com.wallet.system.dto.request.LoginRequest;
import com.wallet.system.dto.response.LoginResponse;
import com.wallet.system.exception.AccountLockedException;
import com.wallet.system.exception.InvalidLoginException;
import com.wallet.system.exception.InvalidPasswordException;
import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.security.JwtTokenProvider;
import com.wallet.system.service.AuthService;
import com.wallet.system.service.email.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepo userRepo;
    private final LoginAttemptCache loginAttemptCache;
    private final UserDetailsCache userDetailsCache;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.login.max-attempts:5}")
    private int maxLoginAttempts;

    @Value("${app.login.lockout-duration-minutes:15}")
    private long lockoutDurationMinutes;

    @Value("${app.password.default-expiry-days:7}")
    private int defaultExpiryDays;

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmail();

        if (loginAttemptCache.getAttemptCount(email) >= maxLoginAttempts) {
            throw new AccountLockedException(lockoutDurationMinutes);
        }

        User user = userRepo.findByEmailWithLock(email).orElse(null);

        if (user == null) {
            loginAttemptCache.incrementAndGet(email);
            int remaining = loginAttemptCache.getRemainingAttempts(email);
            throw new InvalidLoginException(remaining);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (BadCredentialsException e) {
            int count = loginAttemptCache.incrementAndGet(email);
            if (count >= maxLoginAttempts) {
                throw new AccountLockedException(lockoutDurationMinutes);
            }
            throw new InvalidLoginException(maxLoginAttempts - count);
        }

        loginAttemptCache.clear(email);
        userDetailsCache.evict(email);

        if (user.isPasswordChangeRequired()) {
            if (user.isDefaultPasswordExpired()) {
                String newPassword = UserServiceImpl.generatePassword();
                user.renewDefaultPassword(passwordEncoder.encode(newPassword), defaultExpiryDays);
                userRepo.save(user);
                emailService.sendAccountCreated(user.getEmail(), null, newPassword);
            }
            return LoginResponse.passwordChangeRequired(user.getEmail(), user.getFirstName(), user.getLastName());
        }

        user.incrementTokenVersion();
        userRepo.save(user);
        String token = jwtTokenProvider.generateToken(user.getEmail(), user.getTokenVersion());
        return new LoginResponse(token, user.getEmail(), user.getFirstName(), user.getLastName(), false);
    }

    @Override
    public void changePassword(ChangePasswordRequest request) {
        User user = userRepo.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new InvalidPasswordException("Current password is incorrect");
        }

        user.changePassword(passwordEncoder.encode(request.getNewPassword()));
        userRepo.save(user);
        userDetailsCache.evict(user.getEmail());
    }
}
