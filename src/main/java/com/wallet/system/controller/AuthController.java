package com.wallet.system.controller;

import com.wallet.system.config.annotation.RateLimit;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.dto.request.ChangePasswordRequest;
import com.wallet.system.dto.request.LoginRequest;
import com.wallet.system.dto.response.LoginResponse;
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
        String message = response.isPasswordChangeRequired()
                ? "Please reset your default password to continue" : "Login successful";
        return ResponseEntity.ok(ApiResponse.success(message, response));
    }

    @RateLimit(capacity = 5, refillPerMinute = 2)
    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ResponseEntity.ok(ApiResponse.<Void>success("Password changed successfully", null));
    }
}
