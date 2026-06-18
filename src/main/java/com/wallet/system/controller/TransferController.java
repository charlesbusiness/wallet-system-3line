package com.wallet.system.controller;

import com.wallet.system.config.annotation.RateLimit;
import com.wallet.system.dto.ApiResponse;
import com.wallet.system.dto.request.TransferRequest;
import com.wallet.system.dto.response.TransferResponse;
import com.wallet.system.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TransferController {

    private final WalletService walletService;

    @RateLimit(capacity = 10, refillPerMinute = 5)
    @PostMapping("/transfers")
    public ResponseEntity<ApiResponse<TransferResponse>> transferFunds(@Valid @RequestBody TransferRequest request) {
        TransferResponse result = walletService.transferFunds(request);
        return ResponseEntity.ok(ApiResponse.success("Transfer completed successfully", result));
    }
}
