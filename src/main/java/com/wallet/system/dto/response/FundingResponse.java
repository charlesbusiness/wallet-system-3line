package com.wallet.system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public class FundingResponse {
    private Long accountNumber;
    private BigDecimal newBalance;
}
