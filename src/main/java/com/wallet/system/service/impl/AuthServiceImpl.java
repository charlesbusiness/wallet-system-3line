package com.wallet.system.service.impl;

import com.wallet.system.cache.LoginAttemptCache;
import com.wallet.system.dto.LoginRequest;
import com.wallet.system.dto.LoginResponse;
import com.wallet.system.exception.AccountLockedException;
import com.wallet.system.exception.InvalidLoginException;
import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.security.JwtTokenProvider;
import com.wallet.system.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepo userRepo;
    private final LoginAttemptCache loginAttemptCache;

    @Value("${app.login.max-attempts:5}")
    private int maxLoginAttempts;

    @Override
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmail();

        if (loginAttemptCache.getAttemptCount(email) >= maxLoginAttempts) {
            throw new AccountLockedException(0);
        }

        User user = userRepo.findByEmail(email).orElse(null);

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
                throw new AccountLockedException(0);
            }
            throw new InvalidLoginException(maxLoginAttempts - count);
        }

        loginAttemptCache.clear(email);

        String token = jwtTokenProvider.generateToken(user.getEmail());
        return new LoginResponse(token, user.getEmail(), user.getFirstName(), user.getLastName());
    }
}
