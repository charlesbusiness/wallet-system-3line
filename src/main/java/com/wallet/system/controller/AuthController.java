package com.wallet.system.controller;

import com.wallet.system.config.annotation.RateLimit;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.dto.LoginRequest;
import com.wallet.system.dto.LoginResponse;
import com.wallet.system.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @RateLimit(capacity = 5, refillPerMinute = 2)
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }
}
