package com.wallet.system.service.impl;

import com.wallet.system.dto.LoginRequest;
import com.wallet.system.dto.LoginResponse;
import com.wallet.system.model.User;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.security.JwtTokenProvider;
import com.wallet.system.service.AuthService;
import lombok.RequiredArgsConstructor;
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

    @Override
    public LoginResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        User user = userRepo.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        String token = jwtTokenProvider.generateToken(user.getEmail());

        return new LoginResponse(token, user.getEmail(), user.getFirstName(), user.getLastName());
    }
}
