package com.wallet.system.controller;

import com.wallet.system.config.annotation.RateLimit;
import com.wallet.system.dto.response.AccountResponse;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.dto.request.FundingRequest;
import com.wallet.system.dto.response.FundingResponse;
import com.wallet.system.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final WalletService walletService;

    @GetMapping("")
    public ResponseEntity<ApiResponse<List<AccountResponse>>> listAccounts() {
        List<AccountResponse> response = walletService.listAccounts();
        return ResponseEntity.ok(ApiResponse.success("Accounts retrieved successfully", response));
    }

    @RateLimit(capacity = 10, refillPerMinute = 5)
    @PostMapping("/fund")
    public ResponseEntity<ApiResponse<FundingResponse>> fundAccount(@Valid @RequestBody FundingRequest request) {
        FundingResponse response = walletService.fundAccount(request);
        return ResponseEntity.ok(ApiResponse.success("Account funded successfully", response));
    }
}
